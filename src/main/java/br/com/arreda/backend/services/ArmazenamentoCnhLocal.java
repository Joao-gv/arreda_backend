package br.com.arreda.backend.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Guarda o arquivo da CNH em diretório próprio, fora da pasta pública
 * das fotos de perfil. O documento só é lido pela rota de administração
 * (S8-08) — não existe URL pública para a CNH.
 */
@Component
public class ArmazenamentoCnhLocal implements ArmazenamentoCnh {
    private static final Pattern CHAVE_CNH = Pattern.compile("cnh/[0-9a-fA-F-]{36}\\.(jpg|png)");

    private final Path diretorio;

    public ArmazenamentoCnhLocal(
            @Value("${arreda.storage.cnh-dir:./uploads-cnh}") String diretorio) {
        this.diretorio = Path.of(diretorio).toAbsolutePath().normalize();
    }

    @Override
    public String salvar(byte[] conteudo, String extensao) throws IOException {
        Path pastaCnh = diretorio.resolve("cnh");
        Files.createDirectories(pastaCnh);

        String chave = "cnh/" + UUID.randomUUID() + "." + extensao;
        Path destino = resolver(chave);
        Path temporario = Files.createTempFile(pastaCnh, ".cnh-", ".tmp");
        try {
            Files.write(temporario, conteudo);
            try {
                Files.move(temporario, destino, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, destino);
            }
            return chave;
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    @Override
    public byte[] ler(String chave) throws IOException {
        Path arquivo = resolver(chave);
        return Files.exists(arquivo) ? Files.readAllBytes(arquivo) : null;
    }

    @Override
    public void excluir(String chave) throws IOException {
        Files.deleteIfExists(resolver(chave));
    }

    private Path resolver(String chave) {
        if (chave == null || !CHAVE_CNH.matcher(chave).matches()) {
            throw new IllegalArgumentException("Chave de CNH inválida.");
        }

        Path arquivo = diretorio.resolve(chave).normalize();
        if (!arquivo.startsWith(diretorio)) {
            throw new IllegalArgumentException("Chave de CNH inválida.");
        }
        return arquivo;
    }
}
