package br.edu.ifto.pwebII.model.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Registra o histórico de valores de consulta praticados por um médico,
 * preservando as datas de início e encerramento de cada vigência.
 */
@Entity
@Table(name = "valor_consulta")
public class ValorConsulta implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Informe o médico.")
    @ManyToOne(optional = false)
    @JoinColumn(name = "medico_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Medico medico;

    @NotNull(message = "Informe o valor da consulta.")
    @PositiveOrZero(message = "O valor da consulta deve ser maior ou igual a zero.")
    @Column(nullable = false)
    private Double valor;

    @NotNull(message = "Informe a data de início da vigência.")
    @Column(name = "data_inicio_vigencia", nullable = false)
    private LocalDate dataInicioVigencia;

    @Column(name = "data_fim_vigencia")
    private LocalDate dataFimVigencia;

    @Column(name = "data_cadastro", nullable = false)
    private LocalDateTime dataCadastro = LocalDateTime.now();

    public boolean isVigente() {
        LocalDate hoje = LocalDate.now();
        return (dataInicioVigencia == null || !dataInicioVigencia.isAfter(hoje))
                && (dataFimVigencia == null || !dataFimVigencia.isBefore(hoje));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Medico getMedico() {
        return medico;
    }

    public void setMedico(Medico medico) {
        this.medico = medico;
    }

    public Double getValor() {
        return valor;
    }

    public void setValor(Double valor) {
        this.valor = valor;
    }

    public LocalDate getDataInicioVigencia() {
        return dataInicioVigencia;
    }

    public void setDataInicioVigencia(LocalDate dataInicioVigencia) {
        this.dataInicioVigencia = dataInicioVigencia;
    }

    public LocalDate getDataFimVigencia() {
        return dataFimVigencia;
    }

    public void setDataFimVigencia(LocalDate dataFimVigencia) {
        this.dataFimVigencia = dataFimVigencia;
    }

    public LocalDateTime getDataCadastro() {
        return dataCadastro;
    }

    public void setDataCadastro(LocalDateTime dataCadastro) {
        this.dataCadastro = dataCadastro;
    }
}
