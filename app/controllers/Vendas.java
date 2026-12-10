
package controllers;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.io.File;
import java.util.UUID;

import models.Cliente;
import models.ItemVenda;
import models.Medicamento;
import models.Usuario;
import models.Venda;

import play.db.jpa.Transactional;
import play.mvc.Controller;
import play.mvc.With;
import play.libs.Files;
import play.Play;

@With(Seguranca.class)
public class Vendas extends Controller {

    public static void listar() {

        String login = session.get("usuarioLogado");
        String perfil = session.get("perfilUsuario");
        String cpfBusca = params.get("cpf");

        List<Venda> vendas;

        if ("ADMIN".equals(perfil)) {
            vendas = Venda.find("order by data desc").fetch();
        } else {
            Usuario atendente = Usuario.find("byLogin", login).first();

            if (atendente == null) {
                session.clear();
                flash.error("Usuário não encontrado. Faça login novamente.");
                Login.form();
                return;
            }

            vendas = Venda.find(
                "atendente = ?1 order by data desc", atendente
            ).fetch();
        }

        if (cpfBusca != null && !cpfBusca.trim().isEmpty()) {

            String cpfLimpo = cpfBusca.replaceAll("[^0-9]", "");
            List<Venda> vendasFiltradas = new ArrayList<Venda>();

            if (cpfLimpo.length() == 11) {
                for (Venda venda : vendas) {
                    if (venda.cliente != null && venda.cliente.cpf != null) {

                        String cpfCliente =
                            venda.cliente.cpf.replaceAll("[^0-9]", "");

                        if (cpfCliente.equals(cpfLimpo)) {
                            vendasFiltradas.add(venda);
                        }
                    }
                }
            }

            vendas = vendasFiltradas;
        }

        render(vendas, cpfBusca);
    }

    public static void form(Long vendaId) {

        Venda venda = null;
        List<ItemVenda> itens = null;

        if (vendaId != null) {
            venda = Venda.findById(vendaId);

            if (venda == null) {
                flash.error("Venda não encontrada.");
                listar();
                return;
            }

            if (!podeAlterar(venda)) {
                forbidden("Você não tem permissão para acessar esta venda.");
                return;
            }

            if (!"EM_ANDAMENTO".equals(venda.status)) {
                flash.error("Esta venda já foi finalizada.");
                detalhes(venda.id);
                return;
            }

            itens = ItemVenda.find("byVenda", venda).fetch();
        }

        List<Medicamento> medicamentos = Medicamento.find(
            "ativo = true and qtEstoque > 0 order by nome"
        ).fetch();

        render(venda, medicamentos, itens);
    }

    @Transactional
    public static void iniciarVenda() {

        String login = session.get("usuarioLogado");
        String cpf = params.get("cpf");

        if (login == null) {
            flash.error("Faça login para registrar uma venda.");
            Login.form();
            return;
        }

        Usuario atendente = Usuario.find("byLogin", login).first();

        if (atendente == null) {
            session.clear();
            flash.error("Usuário não encontrado. Faça login novamente.");
            Login.form();
            return;
        }

        if (cpf == null || cpf.trim().isEmpty()) {
            flash.error("Informe o CPF do cliente.");
            listar();
            return;
        }

        String cpfLimpo = cpf.replaceAll("[^0-9]", "");

        if (cpfLimpo.length() != 11) {
            flash.error("Informe um CPF com 11 números.");
            listar();
            return;
        }

        List<Cliente> clientes = Cliente.find("ativo = true").fetch();
        Cliente clienteEncontrado = null;

        for (Cliente cliente : clientes) {
            if (cliente.cpf != null) {

                String cpfCliente =
                    cliente.cpf.replaceAll("[^0-9]", "");

                if (cpfCliente.equals(cpfLimpo)) {
                    clienteEncontrado = cliente;
                    break;
                }
            }
        }

        if (clienteEncontrado == null) {
            flash.error(
                "Cliente não encontrado. Cadastre o cliente antes de iniciar a venda."
            );
            listar();
            return;
        }

        Venda venda = new Venda();
        venda.atendente = atendente;
        venda.cliente = clienteEncontrado;
        venda.total = BigDecimal.ZERO;
        venda.status = "EM_ANDAMENTO";
        venda.save();

        flash.success(
            "Venda iniciada para " + clienteEncontrado.nome + "."
        );

        form(venda.id);
    }

    @Transactional
    public static void adicionarItem(
        Long vendaId, Long medicamentoId, Integer quantidade
    ) {

        Venda venda = Venda.findById(vendaId);
        Medicamento medicamento = Medicamento.findById(medicamentoId);

        if (venda == null || medicamento == null) {
            flash.error("Venda ou medicamento não encontrado.");
            listar();
            return;
        }

        if (!podeAlterar(venda)) {
            forbidden("Você não tem permissão para alterar esta venda.");
            return;
        }

        if (!"EM_ANDAMENTO".equals(venda.status)) {
            flash.error("Esta venda não está aberta.");
            listar();
            return;
        }

        if (venda.cliente == null) {
            flash.error("Esta venda não possui cliente identificado.");
            listar();
            return;
        }

        if (quantidade == null || quantidade < 1) {
            flash.error("Informe uma quantidade maior que zero.");
            form(venda.id);
            return;
        }

        if (!medicamento.ativo || medicamento.qtEstoque == null
                || medicamento.preco == null || medicamento.qtEstoque < 1) {
            flash.error("Medicamento indisponível.");
            form(venda.id);
            return;
        }

        ItemVenda item = ItemVenda.find(
            "venda = ?1 and medicamento = ?2", venda, medicamento
        ).first();

        int quantidadeAtual = item == null ? 0 : item.quantidade;
        int novaQuantidade = quantidadeAtual + quantidade;

        if (novaQuantidade > medicamento.qtEstoque) {
            flash.error(
                "Quantidade indisponível. Estoque atual: "
                + medicamento.qtEstoque + "."
            );
            form(venda.id);
            return;
        }

        if (item == null) {
            item = new ItemVenda();
            item.venda = venda;
            item.medicamento = medicamento;
            item.precoUnitario = medicamento.preco;
        }

        item.quantidade = novaQuantidade;
        item.subtotal = item.precoUnitario.multiply(
            BigDecimal.valueOf(novaQuantidade)
        );
        item.save();

        recalcularTotal(venda);

        flash.success("Medicamento adicionado ao carrinho.");
        form(venda.id);
    }

    @Transactional
    public static void removerItem(Long itemId) {

        ItemVenda item = ItemVenda.findById(itemId);

        if (item == null || item.venda == null) {
            flash.error("Item não encontrado.");
            listar();
            return;
        }

        Venda venda = item.venda;

        if (!podeAlterar(venda)
                || !"EM_ANDAMENTO".equals(venda.status)) {
            forbidden("Você não tem permissão para alterar este item.");
            return;
        }

        item.delete();
        recalcularTotal(venda);

        flash.success("Item removido do carrinho.");
        form(venda.id);
    }

    @Transactional
    public static void finalizarVenda(
        Long vendaId, String formaPagamento
    ) {

        Venda venda = Venda.findById(vendaId);

        if (venda == null) {
            flash.error("Venda não encontrada.");
            listar();
            return;
        }

        if (!podeAlterar(venda)) {
            forbidden("Você não tem permissão para finalizar esta venda.");
            return;
        }

        if (!"EM_ANDAMENTO".equals(venda.status)) {
            flash.error("Esta venda já foi finalizada.");
            listar();
            return;
        }

        if (venda.cliente == null) {
            flash.error("Identifique o cliente antes de finalizar a venda.");
            form(venda.id);
            return;
        }

        if (!pagamentoValido(formaPagamento)) {
            flash.error("Selecione uma forma de pagamento válida.");
            form(venda.id);
            return;
        }

        List<ItemVenda> itens = ItemVenda.find("byVenda", venda).fetch();

        if (itens.isEmpty()) {
            flash.error(
                "Adicione pelo menos um medicamento antes de finalizar."
            );
            form(venda.id);
            return;
        }

        for (ItemVenda item : itens) {

            if (item.medicamento == null) {
                flash.error("Existe um item inválido no carrinho.");
                form(venda.id);
                return;
            }

            Medicamento medicamento =
                Medicamento.findById(item.medicamento.id);

            if (medicamento == null) {
                flash.error("Um medicamento do carrinho não foi encontrado.");
                form(venda.id);
                return;
            }

            if (medicamento.exigeReceita && !receitaRegistrada(venda)) {
                flash.error(
                    "Venda bloqueada: " + medicamento.nome
                    + " exige receita médica. Anexe a receita antes de finalizar."
                );
                form(venda.id);
                return;
            }
        }

        for (ItemVenda item : itens) {

            Medicamento medicamento =
                Medicamento.findById(item.medicamento.id);

            int quantidadeTotal = 0;

            for (ItemVenda outro : itens) {
                if (outro.medicamento != null
                        && outro.medicamento.id.equals(item.medicamento.id)) {
                    quantidadeTotal += outro.quantidade;
                }
            }

            if (medicamento == null || !medicamento.ativo
                    || medicamento.qtEstoque == null
                    || medicamento.qtEstoque < quantidadeTotal) {

                flash.error(
                    "Estoque insuficiente para finalizar a venda. "
                    + "Confira o carrinho."
                );
                form(venda.id);
                return;
            }
        }

        BigDecimal total = BigDecimal.ZERO;

        for (ItemVenda item : itens) {
            total = total.add(
                item.precoUnitario.multiply(
                    BigDecimal.valueOf(item.quantidade)
                )
            );
        }

        for (ItemVenda item : itens) {

            Medicamento medicamento =
                Medicamento.findById(item.medicamento.id);

            medicamento.qtEstoque -= item.quantidade;
            medicamento.save();

            item.subtotal = item.precoUnitario.multiply(
                BigDecimal.valueOf(item.quantidade)
            );
            item.save();
        }

        venda.total = total;
        venda.formaPagamento = formaPagamento;
        venda.status = "FINALIZADA";
        venda.save();

        flash.success("Venda finalizada com sucesso!");
        detalhes(venda.id);
    }

    public static void detalhes(Long vendaId) {

        Venda venda = Venda.findById(vendaId);

        if (venda == null) {
            flash.error("Venda não encontrada.");
            listar();
            return;
        }

        if (!podeConsultar(venda)) {
            forbidden("Você não tem permissão para consultar esta venda.");
            return;
        }

        List<ItemVenda> itens = ItemVenda.find("byVenda", venda).fetch();

        boolean podeExcluir =
            "ADMIN".equals(session.get("perfilUsuario"))
            || ("EM_ANDAMENTO".equals(venda.status) && podeAlterar(venda));

        render(venda, itens, podeExcluir);
    }

    @Transactional
    public static void excluir(Long vendaId) {

        Venda venda = Venda.findById(vendaId);

        if (venda == null) {
            flash.error("Venda não encontrada.");
            listar();
            return;
        }

        boolean admin = "ADMIN".equals(session.get("perfilUsuario"));
        boolean propriaVenda = podeAlterar(venda);
        boolean finalizada = "FINALIZADA".equals(venda.status);

        if (!admin && !(propriaVenda && !finalizada)) {
            forbidden("Você não tem permissão para excluir esta venda.");
            return;
        }

        List<ItemVenda> itens = ItemVenda.find("byVenda", venda).fetch();

        if (finalizada) {
            for (ItemVenda item : itens) {
                if (item.medicamento != null) {

                    Medicamento medicamento =
                        Medicamento.findById(item.medicamento.id);

                    if (medicamento != null) {
                        if (medicamento.qtEstoque == null) {
                            medicamento.qtEstoque = 0;
                        }

                        medicamento.qtEstoque += item.quantidade;
                        medicamento.save();
                    }
                }
            }
        }

        for (ItemVenda item : itens) {
            item.delete();
        }

        venda.delete();

        if (finalizada) {
            flash.success("Venda excluída e estoque restaurado.");
        } else {
            flash.success("Venda em andamento excluída.");
        }

        listar();
    }

    @Transactional
    public static void anexarReceita(Long vendaId, File receita) {

        Venda venda = Venda.findById(vendaId);

        if (venda == null) {
            flash.error("Venda não encontrada.");
            listar();
            return;
        }

        if (!podeAlterar(venda)
                || !"EM_ANDAMENTO".equals(venda.status)) {
            forbidden("Você não tem permissão para anexar receita.");
            return;
        }

        if (receita == null || !receita.isFile() || receita.length() == 0) {
            flash.error("Selecione um arquivo de receita válido.");
            form(vendaId);
            return;
        }

        if (receita.length() > 10 * 1024 * 1024) {
            flash.error("O arquivo deve ter no máximo 10 MB.");
            form(vendaId);
            return;
        }

        String nomeOriginal = receita.getName();
        String extensao = "";

        int ponto = nomeOriginal.lastIndexOf(".");

        if (ponto >= 0) {
            extensao = nomeOriginal.substring(ponto).toLowerCase();
        }

        if (!".pdf".equals(extensao)
                && !".jpg".equals(extensao)
                && !".jpeg".equals(extensao)
                && !".png".equals(extensao)) {

            flash.error("Formato inválido. Anexe PDF, JPG ou PNG.");
            form(vendaId);
            return;
        }

        String nomeArquivo = UUID.randomUUID().toString() + extensao;

        File destino = new File(
            Play.applicationPath,
            "public/uploads/" + nomeArquivo
        );

        try {
            destino.getParentFile().mkdirs();
            Files.copy(receita, destino);

            venda.receita = "/public/uploads/" + nomeArquivo;
            venda.save();

            flash.success("Receita anexada com sucesso.");

        } catch (Exception e) {
            flash.error("Não foi possível salvar a receita.");
            form(vendaId);
            return;
        }

        form(vendaId);
    }

    private static boolean receitaRegistrada(Venda venda) {

        if (venda == null || venda.receita == null
                || venda.receita.trim().isEmpty()) {
            return false;
        }

        String prefixo = "/public/uploads/";

        if (!venda.receita.startsWith(prefixo)) {
            return false;
        }

        String nomeArquivo = venda.receita.substring(prefixo.length());

        if (nomeArquivo.contains("/") || nomeArquivo.contains("\\")
                || nomeArquivo.isEmpty()) {
            return false;
        }

        File arquivo = new File(
            Play.applicationPath,
            "public/uploads/" + nomeArquivo
        );

        return arquivo.isFile() && arquivo.length() > 0;
    }

    private static void recalcularTotal(Venda venda) {

        List<ItemVenda> itens = ItemVenda.find("byVenda", venda).fetch();
        BigDecimal total = BigDecimal.ZERO;

        for (ItemVenda item : itens) {
            total = total.add(
                item.precoUnitario.multiply(
                    BigDecimal.valueOf(item.quantidade)
                )
            );
        }

        venda.total = total;
        venda.save();
    }

    private static boolean pagamentoValido(String formaPagamento) {

        return "Dinheiro".equals(formaPagamento)
            || "Pix".equals(formaPagamento)
            || "Cartão de débito".equals(formaPagamento)
            || "Cartão de crédito".equals(formaPagamento);
    }

    private static boolean podeAlterar(Venda venda) {

        String login = session.get("usuarioLogado");

        return login != null && venda != null
            && venda.atendente != null
            && login.equals(venda.atendente.login);
    }

    private static boolean podeConsultar(Venda venda) {

        return "ADMIN".equals(session.get("perfilUsuario"))
            || podeAlterar(venda);
    }
}
