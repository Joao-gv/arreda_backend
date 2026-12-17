## 🏛️ Arquitetura do Backend: Arreda ##
Este documento define o modelo relacional de dados e as diretrizes arquiteturais técnicas do projeto. O modelo abrange os princípios de manutenção, desempenho e a escalabilidade contínua da API do aplicativo visando gerenciar o tráfego da rede de caronas.

Nosso projeto segue a **Arquitetura em Camadas**. O objetivo desse padrão é a *Separação de Responsabilidades*: cada pasta faz apenas uma coisa específica. Se der erro no banco de dados, sabemos exatamente em qual pasta procurar.

---

## 📂 Estrutura de Pastas do Projeto

```text
src/main/java/br/com/arreda/backend/
├── config/          # Configurações do Spring e da aplicação
├── controllers/     # Endpoints HTTP
├── dto/             # Objetos de entrada e saída da API
├── enums/           # Estados e tipos do domínio
├── exception/       # Exceções e tratamento de erros
├── models/          # Entidades JPA
├── repositories/    # Acesso a dados
├── security/        # Autenticação e autorização
├── services/        # Regras de negócio
└── validation/      # Validadores de entrada
```

---

## Diagrama de Banco de Dados (Entidade-Relacionamento)

O diagrama abaixo reflete as sete entidades JPA atuais. Os nomes das entidades estão em português; os nomes das tabelas e colunas correspondem aos mapeamentos JPA e à estratégia de nomes do Hibernate. `PK`, `FK` e `UK` indicam chave primária, estrangeira e única.

```mermaid
erDiagram
    USUARIO {
        long id PK
        string nome
        string email UK
        string senha_hash
        string telefone
        datetime created_at
        datetime updated_at
        boolean email_verificado
        string foto_key
        boolean ativo
        datetime anonimizado_em
        string papel "USUARIO, ADMIN"
    }

    PERFIL_MOTORISTA {
        long id PK
        string cnh UK
        date validade_cnh
        enum status_cnh "NAO_ENVIADA, PENDENTE, APROVADA, REJEITADA"
        string arquivo_cnh
        string arquivo_cnh_verso
        string motivo_rejeicao
        datetime avaliado_em
        long usuario_id FK,UK
        long avaliado_por FK
    }

    VEICULO {
        long id PK
        string placa UK
        string marca
        string modelo
        string cor
        int capacidade_passageiros
        long perfil_motorista_id FK
    }

    CARONA {
        long id PK
        string origem
        string destino
        datetime data_hora_partida
        int vagas_disponiveis
        float valor_sugerido
        enum status "ATIVA, LOTADA, CANCELADA, CONCLUIDA"
        long perfil_motorista_id FK
        long veiculo_id FK
    }

    PARTICIPACAO_CARONA {
        long id PK
        long usuario_id FK
        long carona_id FK
        enum tipo "MOTORISTA, PASSAGEIRO"
        enum status "PENDENTE, CONFIRMADO, REJEITADO, CANCELADO"
    }

    REFRESH_TOKEN {
        long id PK
        string token UK
        datetime data_expiracao
        long usuario_id FK,UK
    }

    TOKEN_VERIFICACAO {
        long id PK
        string token UK
        long usuario_id FK
        enum tipo "CONFIRMACAO_EMAIL, RESET_SENHA"
        datetime expira_em
        datetime usado_em
    }

    USUARIO o|--o| PERFIL_MOTORISTA : possui
    USUARIO o|--o{ PERFIL_MOTORISTA : avalia
    USUARIO o|--o| REFRESH_TOKEN : possui
    USUARIO ||--o{ TOKEN_VERIFICACAO : possui
    PERFIL_MOTORISTA ||--o{ VEICULO : cadastra
    PERFIL_MOTORISTA ||--o{ CARONA : oferece
    VEICULO ||--o{ CARONA : utilizado_em
    USUARIO ||--o{ PARTICIPACAO_CARONA : participa
    CARONA ||--o{ PARTICIPACAO_CARONA : possui
```

Mapeamento das entidades para tabelas: `USUARIO` → `tb_usuarios`, `PERFIL_MOTORISTA` → `tb_perfil_motorista`, `VEICULO` → `tb_veiculos`, `CARONA` → `tb_carona`, `PARTICIPACAO_CARONA` → `tb_participacao_carona`, `REFRESH_TOKEN` → `refresh_token` e `TOKEN_VERIFICACAO` → `token_verificacao`.

As fotos de perfil e os arquivos de CNH ficam no sistema de arquivos, não como colunas binárias no PostgreSQL. `foto_key`, `arquivo_cnh` e `arquivo_cnh_verso` guardam as chaves/caminhos usados pela aplicação. As coordenadas ou resultados de rotas não aparecem no modelo persistido atual.
