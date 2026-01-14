package service;

import dao.CapitaoDAO;
import dao.EmbarcacaoDAO;
import model.Capitao;
import model.Eclusa;
import model.Embarcacao;
import factory.EmbarcacaoFactory;
import java.util.List;
import java.util.ArrayList;

public class EclusaService {
    
    private Eclusa model;
    private CapitaoDAO capitaoDAO;
    private EmbarcacaoDAO embarcacaoDAO;

    public EclusaService(Eclusa model) {
        this.model = model;
        this.capitaoDAO = new CapitaoDAO();
        this.embarcacaoDAO = new EmbarcacaoDAO();
        
        this.carregarFilaDoBanco();
    }
    
    private void carregarFilaDoBanco() {
        try {
            // Carrega as embarcações salvas no banco para a memória (fila)
            List<Embarcacao> salvas = embarcacaoDAO.listarTodas(model.getTamanho(), capitaoDAO);
            
            if (model.getFila() != null && salvas != null) {
                model.getFila().addAll(salvas);
            }
        } catch (Exception e) {
            System.out.println("Aviso: Não foi possível carregar a fila do banco: " + e.getMessage());
        }
    }

    // ========================================================================
    // REGRAS DE NEGÓCIO: CAPITÃES
    // ========================================================================

    public void cadastrarCapitao(String nome, String licencaTexto, String contato) throws Exception {
        if (nome == null || nome.trim().isEmpty() || 
            licencaTexto == null || licencaTexto.trim().isEmpty() || 
            contato == null || contato.trim().isEmpty()) {
            throw new Exception("Todos os dados do capitão são obrigatórios.");
        }

        try {
            int numLicenca = Integer.parseInt(licencaTexto);
            if (numLicenca <= 0) throw new Exception("O número da licença deve ser positivo.");

            if (capitaoDAO.existe(numLicenca)) {
                throw new Exception("Erro: Já existe um capitão cadastrado com a licença " + numLicenca + "!");
            }
            
            Capitao novo = new Capitao(nome, numLicenca, contato);
            capitaoDAO.salvar(novo);
            
        } catch (NumberFormatException e) {
            throw new Exception("A licença do capitão deve conter apenas números.");
        }
    }

    public void removerCapitao(Capitao capitao) throws Exception {
        if (capitao == null) throw new Exception("Selecione um capitão para remover.");
        capitaoDAO.deletar(capitao.getNumLicenca());
    }

    public void atualizarCapitao(Capitao capitao, String novoNome, String novaLicencaTxt, String novoContato) throws Exception {
        if (capitao == null) throw new Exception("Selecione um capitão para atualizar.");
        if (novoNome == null || novoNome.trim().isEmpty() || 
            novaLicencaTxt == null || novaLicencaTxt.trim().isEmpty() || 
            novoContato == null) {
            throw new Exception("Preencha todos os campos.");
        }

        int novaLicenca;
        try {
            novaLicenca = Integer.parseInt(novaLicencaTxt);
            if (novaLicenca <= 0) throw new Exception("Licença deve ser positiva.");
        } catch (NumberFormatException e) {
            throw new Exception("Licença inválida.");
        }

        int licencaAntiga = capitao.getNumLicenca();

        if (novaLicenca != licencaAntiga) {
            if (capitaoDAO.existe(novaLicenca)) {
                throw new Exception("A licença " + novaLicenca + " já pertence a outro capitão!");
            }
        }

        capitao.setNome(novoNome);
        capitao.setNumLicenca(novaLicenca);
        capitao.setContato(novoContato);
        
        capitaoDAO.atualizar(capitao, licencaAntiga);
    }

    public String gerarRelatorioCapitaes() {
        try {
            List<Capitao> lista = capitaoDAO.listarTodos();
            if (lista.isEmpty()) return "Nenhum capitão cadastrado.";
            
            StringBuilder sb = new StringBuilder();
            for (Capitao c : lista) {
                sb.append("Nome: ").append(c.getNome())
                  .append(" | Licença: ").append(c.getNumLicenca())
                  .append(" | Contato: ").append(c.getContato())
                  .append("\n------------------------------------------------------\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Erro ao buscar dados: " + e.getMessage();
        }
    }

    public Capitao[] getArrayCapitaes() {
        try {
            List<Capitao> lista = capitaoDAO.listarTodos();
            return lista.toArray(new Capitao[0]);
        } catch (Exception e) {
            e.printStackTrace();
            return new Capitao[0];
        }
    }
    
    public boolean temCapitaes() {
        return getArrayCapitaes().length > 0;
    }

    // ========================================================================
    // REGRAS DE NEGÓCIO: EMBARCAÇÕES
    // ========================================================================
    
    public void adicionarEmbarcacao(String tipo, float comprimento, float largura, 
                                    String origem, String destino, String pais, int cI, 
                                    Capitao capitao, String sentido, Object... extras) throws Exception {
        
        this.validarCapitaoDisponivel(capitao);

        Embarcacao nova = EmbarcacaoFactory.criar(
            tipo, model.getTamanho(), comprimento, largura, 
            origem, destino, pais, cI, capitao, sentido, extras
        );

        boolean adicionou = model.setEmbarcacoes(cI, nova);
        if (!adicionou) {
            throw new Exception("Já existe uma embarcação com esse ID (" + cI + ") na fila.");
        }
        
        // Salva no Banco de Dados
        embarcacaoDAO.salvar(nova);
    }
    
    public void removerEmbarcacaoDoBanco(int id) {
        try {
            embarcacaoDAO.excluir(id);
        } catch (Exception e) {
            System.out.println("Erro ao remover embarcação do banco: " + e.getMessage());
        }
    }

    private void validarCapitaoDisponivel(Capitao capitao) throws Exception {
        if (capitao == null) return; 
        int licencaAlvo = capitao.getNumLicenca();

        if (model.getFila() != null) {
            for (Embarcacao e : model.getFila()) {
                if (e.getCapitao() != null && e.getCapitao().getNumLicenca() == licencaAlvo) {
                    throw new Exception("O Capitão " + capitao.getNome() + " já está na fila!");
                }
            }
        }

        Embarcacao naEclusa = model.getEmbarcacaoNaEclusa();
        if (naEclusa != null && naEclusa.getCapitao() != null) {
            if (naEclusa.getCapitao().getNumLicenca() == licencaAlvo) {
                throw new Exception("O Capitão " + capitao.getNome() + " está cruzando a eclusa agora!");
            }
        }
    }
    
    // ========================================================================
    // VALIDAÇÕES DA ECLUSA
    // ========================================================================
    
    public void validarAbertura() throws Exception {
        if (!model.getStatus().equals("seca") && !model.getStatus().equals("cheia")) 
            throw new Exception("A eclusa só pode ser aberta se estiver totalmente Seca ou Cheia.");
    }
    
    public void validarEnchimento() throws Exception {
        if (model.getPorta()) throw new Exception("Feche a eclusa primeiro.");
        if (!model.getStatus().equals("seca")) throw new Exception("A eclusa precisa estar seca para encher.");
    }
    
    public void validarSecagem() throws Exception {
        if (model.getPorta()) throw new Exception("Feche a eclusa primeiro.");
        if (!model.getStatus().equals("cheia")) throw new Exception("A eclusa precisa estar cheia para secar.");
    }
    
    public void validarAtualizacaoEclusa(float comp, float larg, float capMax, float capMin, float vazao) throws Exception {
         if (comp < 0 || larg < 0 || capMax < 0 || capMin < 0 || vazao < 0) throw new Exception("Valores não podem ser negativos.");
         if (capMin > capMax) throw new Exception("Capacidade Mínima não pode ser maior que a Máxima.");
    }
}