
package controllers;

import java.util.List;

import models.Cliente;
import play.data.validation.Valid;
import play.mvc.Controller;
import play.mvc.With;

@With(Seguranca.class)
public class Clientes extends Controller {

    public static void listar() {

        List<Cliente> clientes = Cliente.find(
            "ativo = true"
        ).fetch();

        render(clientes);
    }

    public static void form() {
        render();
    }

    public static void salvar(@Valid Cliente cliente) {

        if (validation.hasErrors()) {
            params.flash();
            validation.keep();
            form();
            return;
        }

        if (cliente == null || cliente.nome == null
                || cliente.nome.trim().isEmpty()) {

            flash.error("Informe o nome do cliente.");
            form();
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

        render(cliente);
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
            editar(cliente.id);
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
