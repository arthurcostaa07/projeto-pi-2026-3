
package controllers;

import models.Usuario;
import play.mvc.Before;
import play.mvc.Controller;

public class Seguranca extends Controller {

    @Before
    static void verificarAutenticacao() {

        // 1. Verifica se existe uma sessão ativa
        String login = session.get("usuarioLogado");

        if (login == null || login.trim().isEmpty()) {
            session.clear();
            flash.error("Você precisa estar logado para acessar o sistema.");
            redirect("Login.form");
            return;
        }

        // 2. Busca o usuário no banco de dados
        Usuario usuario = Usuario.find(
            "login = ?1",
            login
        ).first();

        // 3. Verifica se o usuário ainda existe e possui perfil
        if (usuario == null || usuario.perfil == null
                || usuario.perfil.nome == null) {

            session.clear();
            flash.error("Sessão inválida. Faça login novamente.");
            redirect("Login.form");
            return;
        }

        // 4. Atualiza o perfil armazenado na sessão
        String perfil = usuario.perfil.nome;

        session.put("perfilUsuario", perfil);

        // 5. Verifica se a ação exige acesso de administrador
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
