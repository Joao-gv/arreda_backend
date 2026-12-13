package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Máquina de estados da CNH do motorista (S8-07).
 * Envio: guarda o documento em diretório não público, define PENDENTE e
 * limpa qualquer rejeição/auditoria anterior. O status só sai de PENDENTE
 * pela moderação da coordenação (S8-08).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CnhService {

    public static final long TAMANHO_MAXIMO_BYTES = 2L * 1024 * 1024;
    private static final long PIXELS_MAXIMOS = 20_000_000L;

    private final PerfilMotoristaRepository perfilMotoristaRepository;
    private final ArmazenamentoCnh armazenamento;

    @Transactional
    public MotoristaCnhStatusDTO enviarCnh(Usuario usuarioLogado, MultipartFile frente, MultipartFile verso) {
        PerfilMotorista perfil = buscarPerfil(usuarioLogado.getId());
        byte[] conteudoFrente = validarImagem(frente, "frente");
        byte[] conteudoVerso = validarImagem(verso, "verso");
        String chaveFrenteNova = null;
        String chaveVersoNova = null;
        try {
            chaveFrenteNova = salvar(conteudoFrente);
            chaveVersoNova = salvar(conteudoVerso);
        } catch (IOException | RuntimeException e) {
            excluirSilenciosamente(chaveFrenteNova);
            excluirSilenciosamente(chaveVersoNova);
            throw new IllegalStateException("Não foi possível salvar as imagens da CNH.", e);
        }

        String chaveFrenteAntiga = perfil.getArquivoCnh();
        String chaveVersoAntiga = perfil.getArquivoCnhVerso();
        perfil.setArquivoCnh(chaveFrenteNova);
        perfil.setArquivoCnhVerso(chaveVersoNova);
        perfil.setStatusCnh(StatusCnh.PENDENTE);
        perfil.setMotivoRejeicao(null);
        perfil.setAvaliadoPor(null);
        perfil.setAvaliadoEm(null);
        try {
            perfilMotoristaRepository.save(perfil);
        } catch (RuntimeException e) {
            excluirSilenciosamente(chaveFrenteNova);
            excluirSilenciosamente(chaveVersoNova);
            throw e;
        }
        limparArquivosAoConcluir(chaveFrenteNova, chaveVersoNova, chaveFrenteAntiga, chaveVersoAntiga);
        return paraStatusDTO(perfil);
    }

    @Transactional(readOnly = true)
    public MotoristaCnhStatusDTO obterStatus(Usuario usuarioLogado) {
        PerfilMotorista perfil = buscarPerfil(usuarioLogado.getId());
        return paraStatusDTO(perfil);
    }

    private PerfilMotorista buscarPerfil(Long usuarioId) {
        return perfilMotoristaRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Você precisa ter um perfil de motorista para enviar a CNH."));
    }

    /**
     * Reaproveita as validações de arquivo da S7-09 (assinatura JPEG/PNG real,
     * tamanho e resolução), sem redimensionar: o documento precisa permanecer
     * legível para a coordenação conferir os dados.
     */
    private String salvar(byte[] conteudo) throws IOException {
        String extensao = "JPEG".equalsIgnoreCase(identificarAssinatura(conteudo)) ? "jpg" : "png";
        return armazenamento.salvar(conteudo, extensao);
    }

    private byte[] validarImagem(MultipartFile arquivo, String lado) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Envie a imagem da frente e do verso da CNH.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO_BYTES) {
            throw new RegraDeNegocioException("A imagem da " + lado + " da CNH deve ter no máximo 2 MB.");
        }

        try {
            byte[] bytes = arquivo.getBytes();
            String formatoAssinatura = identificarAssinatura(bytes);
            if (formatoAssinatura == null) {
                throw new RegraDeNegocioException("A imagem da " + lado + " da CNH deve ser JPEG ou PNG válida.");
            }
            decodificarImagem(bytes, formatoAssinatura);
            return bytes;
        } catch (RegraDeNegocioException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new RegraDeNegocioException("Não foi possível processar a imagem da " + lado + " da CNH.");
        }
    }

    private String identificarAssinatura(byte[] bytes) {
        boolean jpeg = bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
        boolean png = bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A;
        return jpeg ? "JPEG" : png ? "PNG" : null;
    }

    private void decodificarImagem(byte[] bytes, String formatoEsperado) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (entrada == null) {
                throw new RegraDeNegocioException("A imagem da CNH enviada é inválida.");
            }

            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                throw new RegraDeNegocioException("A imagem da CNH enviada é inválida.");
            }

            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                if (!formatoEsperado.equalsIgnoreCase(leitor.getFormatName())) {
                    throw new RegraDeNegocioException("A imagem da CNH deve ser JPEG ou PNG válida.");
                }
                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);
                if (largura <= 0 || altura <= 0 || (long) largura * altura > PIXELS_MAXIMOS) {
                    throw new RegraDeNegocioException("A resolução da imagem excede o limite permitido.");
                }
            } finally {
                leitor.dispose();
            }
        } catch (RegraDeNegocioException e) {
            throw e;
        } catch (IOException e) {
            throw new RegraDeNegocioException("A imagem da CNH enviada é inválida.");
        }
    }

    private void limparArquivosAoConcluir(String frenteNova, String versoNovo,
                                          String frenteAntiga, String versoAntigo) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    excluirSilenciosamente(frenteAntiga);
                    excluirSilenciosamente(versoAntigo);
                } else {
                    excluirSilenciosamente(frenteNova);
                    excluirSilenciosamente(versoNovo);
                }
            }
        });
    }

    private void excluirSilenciosamente(String chave) {
        if (chave == null) {
            return;
        }
        try {
            armazenamento.excluir(chave);
        } catch (IOException | RuntimeException e) {
            log.warn("Não foi possível limpar o arquivo de CNH {}.", chave, e);
        }
    }

    private MotoristaCnhStatusDTO paraStatusDTO(PerfilMotorista perfil) {
        boolean enviada = perfil.getArquivoCnh() != null && perfil.getArquivoCnhVerso() != null;
        return new MotoristaCnhStatusDTO(
                enviada ? perfil.getStatusCnh() : StatusCnh.NAO_ENVIADA,
                enviada ? perfil.getMotivoRejeicao() : null,
                perfil.getValidadeCnh(),
                enviada ? perfil.getAvaliadoEm() : null
        );
    }
}
