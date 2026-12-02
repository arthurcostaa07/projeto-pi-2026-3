package models;

import javax.persistence.Entity;

import play.data.validation.Required;
import play.db.jpa.Model;

@Entity
public class Cliente extends Model {

    @Required
    public String nome;

    public String cpf;
    public String telefone;
    public String email;

    public String cep;
    public String logradouro;
    public String numero;
    public String complemento;
    public String bairro;
    public String cidade;
    public String estado;

    public boolean ativo = true;
}