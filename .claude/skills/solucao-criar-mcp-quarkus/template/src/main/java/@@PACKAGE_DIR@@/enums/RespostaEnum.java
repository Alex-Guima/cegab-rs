package @@BASE_PACKAGE@@.enums;

import lombok.Getter;

@Getter
public enum RespostaEnum {
    SUCESSO_OPERACAO(200, "Operação realizada com sucesso."),
    FALHA_GERAL(300, "Falha geral de processamento."),
    FALHA_BD(301, "Falha ao ler/gravar dados em disco(IO)."),
    FALHA_ACESSAR_BD(301, "Falha ao ler/gravar dados no banco de dados."),
    FALHA_ERRO_FILA(301, "Erro de comunicação ao acessar a Fila MQ"),
    ENTIDADE_NAO_ENCONTRADA(350, "Não foi possível encontrar o registro através do identificador informado."),
    REGISTRO_EXISTENTE(352, "Já existe registro com os dados informados."),
    ID_INFORMADO(353, "Registro com o id definido de maneira incorreta"),
    NOME_NAO_INFORMADO(354, "Registro com o atributo nome não informado."),
    DADOS_GRAVADOS(355, "Dados gravados com sucesso."),
    DADOS_ALTERADOS(356, "Alteração realizada com sucesso."),
    DADOS_EXCLUIDOS(357, "Exclusão realizada com sucesso."),
    FALHA_TOKEN_USUARIO(358, "Não foi possível extrair as informações do usuário a partir do token informado."),
    FALHA_PARCELA_SEM_HISTORICO(359, "Não foi possível encontrar o histórico da parcela para realizar o desbloqueio."),
    FALHA_SERVIDOR(360, "Problemas de acesso ao servidor."),
    FALHA_USUARIO_AUTENTICAR(361, "Falha ao autenticar usuário."),
    FALHA_PARAMETRO_INFORMADA(400, "O parâmetro não informado."),
    FALHA_BD_CONSTRAINT_PBS2IB13(400, "Já existe Tipo de Conta com o Segmento e Produto informados."),
    FALHA_BD_CONSTRAINT_PBS2IB21(400, "Já existe Propriedade de Conta com Tipo de Conta e Propriedade de Produto informados."),
    FALHA_ERRO_RELATORIO(404, "Não existe relatórios associado a esse perfil."),
    FALHA_ERRO_PARSE(301, "falha na formação das competências anteriores a competência da folha atual."),
    FALHA_ERRO_GRUPO_ARQUIVO(301, "Falha ao identificar o Grupo Operacional."),
    FALHA_ERRO_TIPO_ARQUIVO(301, "Tipo de Arquivo não definido."),
    FALHA_ERRO_EXCLUIR_ARQUIVO(301, "Tipo de Arquivo não definido."),
    FALHA_ERRO_COMPETENCIA_ARQUIVO(301, "Exclusão não realizada. O arquivo foi enviado para processamento."),
    FALHA_ERRO_USER_PROCESS_FAIL(340, "Falha ao validar usuário.");

    private final int codigoRetorno;
    private final String mensagem;

    RespostaEnum(final int codigoRetorno, final String mensagem) {
        this.codigoRetorno = codigoRetorno;
        this.mensagem = mensagem;
    }

    public int getCodigoRetorno() {
        return codigoRetorno;
    }

    public String getMensagem() {
        return mensagem;
    }
}


