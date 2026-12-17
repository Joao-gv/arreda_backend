package br.com.arreda.backend.services;

import java.io.IOException;

public interface ArmazenamentoCnh {
    String salvar(byte[] conteudo, String extensao) throws IOException;

    byte[] ler(String chave) throws IOException;

    void excluir(String chave) throws IOException;
}
