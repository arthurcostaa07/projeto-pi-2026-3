
package controllers;

import java.math.BigDecimal;
import java.util.List;

import models.Cliente;
import models.Venda;

import play.data.validation.Valid;
import play.mvc.Controller;
import play.mvc.With;

@With(Seguranca.class)
public class Clientes extends Controller {

    public static void listar() {
        List<Cliente> clientes = Cliente.find("ativo = true").fetch();
        render(clientes);
    }

    public static void form() {
        Cliente cliente = new Cliente();
        render(cliente);
    }

    public static void salvar(@Valid Cliente cliente) {
        if (cliente == null) {
            flash.error("Dados do cliente inválidos.");
            form();
            return;
        }

        if (validation.hasErrors()) {
            params.flash();
            validation.keep();
            render("Clientes/form.html", cliente);
            return;
        }

        if (cliente.nome == null || cliente.nome.trim().isEmpty()) {
            flash.error("Informe o nome do cliente.");
            render("Clientes/form.html", cliente);
            return;
        }

        if (cliente.cpf == null || cliente.cpf.trim().isEmpty()) {
            flash.error("Informe o CPF do cliente.");
            render("Clientes/form.html", cliente);
            return;
        }

        cliente.cpf = cliente.cpf.replaceAll("\\D", "");

        if (!Cliente.validarCPF(cliente.cpf)) {
            flash.error("CPF inválido. Verifique os números informados.");
            render("Clientes/form.html", cliente);
            return;
        }

        Cliente existente = Cliente.find(
            "cpf = ?1 AND ativo = true",
            cliente.cpf
        ).first();

        if (existente != null) {
            flash.error("Já existe um cliente cadastrado com este CPF.");
            render("Clientes/form.html", cliente);
            return;
        }

        cliente.nome = cliente.nome.trim();
        cliente.ativo = true;
        cliente.save();

        flash.success("Cliente cadastrado com sucesso.");
        listar();
    }

    public static void editar(Long id) {
        Cliente cliente = Cliente.findById(id);

        if (cliente == null || !cliente.ativo) {
            flash.error("Cliente não encontrado.");
            listar();
            return;
        }

        render("Clientes/form.html", cliente);
    }

    public static void atualizar(Cliente dados) {
        if (dados == null || dados.id == null) {
            flash.error("Dados do cliente inválidos.");
            listar();
            return;
        }

        Cliente cliente = Cliente.findById(dados.id);

        if (cliente == null || !cliente.ativo) {
            flash.error("Cliente não encontrado.");
            listar();
            return;
        }

        if (dados.nome == null || dados.nome.trim().isEmpty()) {
            flash.error("Informe o nome do cliente.");
            render("Clientes/form.html", cliente);
            return;
        }

        if (dados.cpf == null || dados.cpf.trim().isEmpty()) {
            flash.error("Informe o CPF do cliente.");
            render("Clientes/form.html", cliente);
            return;
        }

        dados.cpf = dados.cpf.replaceAll("\\D", "");

        if (!Cliente.validarCPF(dados.cpf)) {
            flash.error("CPF inválido. Verifique os números informados.");
            render("Clientes/form.html", cliente);
            return;
        }

        Cliente existente = Cliente.find(
            "cpf = ?1 AND ativo = true AND id <> ?2",
            dados.cpf,
            cliente.id
        ).first();

        if (existente != null) {
            flash.error("Outro cliente já está cadastrado com este CPF.");
            render("Clientes/form.html", cliente);
            return;
        }

        cliente.nome = dados.nome.trim();
        cliente.cpf = dados.cpf;
        cliente.telefone = dados.telefone;
        cliente.email = dados.email;
        cliente.cep = dados.cep;
        cliente.logradouro = dados.logradouro;
        cliente.numero = dados.numero;
        cliente.complemento = dados.complemento;
        cliente.bairro = dados.bairro;
        cliente.cidade = dados.cidade;
        cliente.estado = dados.estado;

        cliente.save();

        flash.success("Cliente atualizado com sucesso.");
        listar();
    }

    public static void detalhes(Long id) {
        Cliente cliente = Cliente.findById(id);

        if (cliente == null || !cliente.ativo) {
            flash.error("Cliente não encontrado.");
            listar();
            return;
        }

        List<Venda> todasVendas = Venda.find(
            "cliente = ?1 order by data desc",
            cliente
        ).fetch();

        List<Venda> vendasConcluidas = Venda.find(
            "cliente = ?1 and status = ?2 order by data desc",
            cliente,
            "FINALIZADA"
        ).fetch();

        BigDecimal totalGasto = BigDecimal.ZERO;

        for (Venda venda : vendasConcluidas) {
            if (venda.total != null) {
                totalGasto = totalGasto.add(venda.total);
            }
        }

        int quantidadeVendas = vendasConcluidas.size();

        render(
            cliente,
            todasVendas,
            vendasConcluidas,
            totalGasto,
            quantidadeVendas
        );
    }

    public static void remover(Long id) {
        Cliente cliente = Cliente.findById(id);

        if (cliente == null || !cliente.ativo) {
            flash.error("Cliente não encontrado.");
            listar();
            return;
        }

        cliente.ativo = false;
        cliente.save();

        flash.success("Cliente removido com sucesso.");
        listar();
    }
}
