
package controllers;

import models.Usuario;
import play.mvc.Before;
import play.mvc.Controller;

public class Seguranca extends Controller {

    @Before
    static void verificarAutenticacao() {

        String login = session.get("usuarioLogado");

        if (login == null || login.trim().isEmpty()) {
            session.clear();
            flash.error("Você precisa estar logado para acessar o sistema.");
            Login.form();
            return;
        }

        Usuario usuario = Usuario.find(
            "login = ?1",
            login
        ).first();

        if (usuario == null || usuario.perfil == null
                || usuario.perfil.nome == null) {

            session.clear();
            flash.error("Sessão inválida. Faça login novamente.");
            Login.form();
            return;
        }

        String perfil = usuario.perfil.nome;

        session.put("perfilUsuario", perfil);

        Administrador adminAnnotation =
            getActionAnnotation(Administrador.class);

        if (adminAnnotation != null && !"ADMIN".equals(perfil)) {

            forbidden(
                "Acesso restrito aos administradores do sistema."
            );

            return;
        }
    }
}
