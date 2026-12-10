
package controllers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import play.data.validation.Valid;
import play.mvc.Controller;
import play.mvc.With;

import models.Categoria;
import models.Medicamento;

@With(Seguranca.class)
public class Medicamentos extends Controller {

    @Administrador
    public static void form() {

        List<Categoria> categorias = Categoria.find(
            "ativa is null or ativa = true"
        ).fetch();

        render(categorias);
    }

    public static void listar() {

        List<Medicamento> medicamentos = Medicamento.find(
            "ativo = true"
        ).fetch();

        List<String> historicoMedicamentos = obterHistorico();

        render(medicamentos, historicoMedicamentos);
    }

    @Administrador
    public static void salvar(@Valid Medicamento medicamento) {

        if (medicamento == null) {
            flash.error("Não foi possível cadastrar o medicamento.");
            form();
            return;
        }

        if (validation.hasErrors()) {
            params.flash();
            validation.keep();
            form();
            return;
        }

        if (medicamento.nome == null || medicamento.nome.trim().isEmpty()) {
            flash.error("Informe o nome do medicamento.");
            form();
            return;
        }

        if (medicamento.descricao == null || medicamento.descricao.trim().isEmpty()) {
            flash.error("Informe a descrição do medicamento.");
            form();
            return;
        }

        if (medicamento.preco == null || medicamento.preco.doubleValue() < 0) {
            flash.error("Informe um preço válido.");
            form();
            return;
        }

        if (medicamento.qtEstoque == null || medicamento.qtEstoque < 0) {
            flash.error("Informe uma quantidade de estoque válida.");
            form();
            return;
        }

        if (medicamento.categoria == null || medicamento.categoria.id == null) {
            flash.error("Selecione uma categoria.");
            form();
            return;
        }

        Categoria categoria = Categoria.findById(medicamento.categoria.id);

        if (categoria == null) {
            flash.error("Categoria não encontrada.");
            form();
            return;
        }

        medicamento.nome = medicamento.nome.trim();
        medicamento.descricao = medicamento.descricao.trim();
        medicamento.categoria = categoria;
        medicamento.ativo = true;

        medicamento.save();

        adicionarAoHistorico(medicamento.nome);

        flash.success("Medicamento cadastrado com sucesso.");

        listar();
    }

    @Administrador
    public static void editar(Long id) {

        Medicamento medicamento = Medicamento.findById(id);

        if (medicamento == null || !medicamento.ativo) {
            flash.error("Medicamento não encontrado.");
            listar();
            return;
        }

        List<Categoria> categorias = Categoria.find(
            "ativa is null or ativa = true"
        ).fetch();

        render(medicamento, categorias);
    }

    @Administrador
    public static void atualizar(@Valid Medicamento dados) {

        if (dados == null || dados.id == null) {
            flash.error("Não foi possível atualizar o medicamento.");
            listar();
            return;
        }

        Medicamento medicamento = Medicamento.findById(dados.id);

        if (medicamento == null || !medicamento.ativo) {
            flash.error("Medicamento não encontrado.");
            listar();
            return;
        }

        if (dados.nome == null || dados.nome.trim().isEmpty()) {
            flash.error("Informe o nome do medicamento.");
            editar(medicamento.id);
            return;
        }

        if (dados.descricao == null || dados.descricao.trim().isEmpty()) {
            flash.error("Informe a descrição do medicamento.");
            editar(medicamento.id);
            return;
        }

        if (dados.preco == null || dados.preco.doubleValue() < 0) {
            flash.error("Informe um preço válido, maior ou igual a zero.");
            editar(medicamento.id);
            return;
        }

        if (dados.qtEstoque == null || dados.qtEstoque < 0) {
            flash.error("Informe uma quantidade de estoque válida, maior ou igual a zero.");
            editar(medicamento.id);
            return;
        }

        if (dados.categoria == null || dados.categoria.id == null) {
            flash.error("Selecione uma categoria.");
            editar(medicamento.id);
            return;
        }

        Categoria categoria = Categoria.findById(dados.categoria.id);

        if (categoria == null) {
            flash.error("Categoria não encontrada.");
            editar(medicamento.id);
            return;
        }

        medicamento.nome = dados.nome.trim();
        medicamento.descricao = dados.descricao.trim();
        medicamento.preco = dados.preco;
        medicamento.qtEstoque = dados.qtEstoque;
        medicamento.categoria = categoria;
        medicamento.exigeReceita = dados.exigeReceita;

        medicamento.save();

        flash.success("Medicamento atualizado com sucesso.");

        listar();
    }

    @Administrador
    public static void remover(Long id) {

        Medicamento medicamento = Medicamento.findById(id);

        if (medicamento == null) {
            flash.error("Medicamento não encontrado.");
            listar();
            return;
        }

        medicamento.ativo = false;
        medicamento.save();

        flash.success("Medicamento removido com sucesso.");

        listar();
    }

    public static void pesquisar(String nome) {

        if (nome == null) {
            nome = "";
        }

        flash.put("nome", nome);

        List<Medicamento> medicamentos = Medicamento.find(
            "byNomeLikeAndAtivo",
            "%" + nome.trim() + "%",
            true
        ).fetch();

        List<String> historicoMedicamentos = obterHistorico();

        render("Medicamentos/listar.html", medicamentos, historicoMedicamentos);
    }

    private static void adicionarAoHistorico(String nome) {

        String historico = session.get("historicoMedicamentos");

        if (historico == null || historico.trim().isEmpty()) {
            historico = nome;
        } else {
            historico = nome + "|" + historico;
        }

        String[] itens = historico.split("\\|");
        StringBuilder novoHistorico = new StringBuilder();

        int limite = Math.min(itens.length, 5);

        for (int i = 0; i < limite; i++) {
            if (i > 0) {
                novoHistorico.append("|");
            }

            novoHistorico.append(itens[i]);
        }

        session.put("historicoMedicamentos", novoHistorico.toString());
    }

    private static List<String> obterHistorico() {

        String historico = session.get("historicoMedicamentos");

        List<String> resultado = new ArrayList<String>();

        if (historico != null && !historico.trim().isEmpty()) {
            resultado.addAll(Arrays.asList(historico.split("\\|")));
        }

        return resultado;
    }
}
