package br.edu.ifto.pwebII.service;

import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.ValorConsulta;
import br.edu.ifto.pwebII.model.jdbc.repository.MedicoRepository;
import br.edu.ifto.pwebII.model.jdbc.repository.ValorConsultaRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Regras de negócio para o gerenciamento de valores de consulta por médico,
 * mantendo o histórico completo de vigências e recuperando o valor vigente por data.
 */
@Service
public class ValorConsultaService {

    private final ValorConsultaRepository valorConsultaRepository;
    private final MedicoRepository medicoRepository;

    public ValorConsultaService(ValorConsultaRepository valorConsultaRepository,
                                MedicoRepository medicoRepository) {
        this.valorConsultaRepository = valorConsultaRepository;
        this.medicoRepository = medicoRepository;
    }

    /**
     * Registra um novo valor de consulta para o médico a partir de {@code dataInicioVigencia},
     * encerrando a vigência anterior sem sobrescrever o histórico.
     */
    @Transactional
    public ValorConsulta registrarNovoValor(Medico medico, Double valor, LocalDate dataInicioVigencia) {
        if (medico == null || medico.getId() == null) {
            throw new IllegalArgumentException("Médico inválido.");
        }
        if (valor == null || valor < 0) {
            throw new IllegalArgumentException("Informe um valor válido (maior ou igual a zero).");
        }
        LocalDate inicio = dataInicioVigencia != null ? dataInicioVigencia : LocalDate.now();

        ValorConsulta vigenteAtual = valorConsultaRepository.vigenteAberto(medico.getId());
        if (vigenteAtual != null) {
            if (inicio.isBefore(vigenteAtual.getDataInicioVigencia())) {
                throw new IllegalArgumentException(
                        "A data de início da vigência não pode ser anterior à vigência atual ("
                                + vigenteAtual.getDataInicioVigencia() + ").");
            }
            LocalDate fimAnterior = inicio.isAfter(vigenteAtual.getDataInicioVigencia())
                    ? inicio.minusDays(1)
                    : inicio;
            vigenteAtual.setDataFimVigencia(fimAnterior);
            valorConsultaRepository.update(vigenteAtual);
        }

        ValorConsulta novo = new ValorConsulta();
        novo.setMedico(medico);
        novo.setValor(valor);
        novo.setDataInicioVigencia(inicio);
        novo.setDataFimVigencia(null);
        novo.setDataCadastro(LocalDateTime.now());
        valorConsultaRepository.save(novo);

        // Mantém Medico.valorConsulta sincronizado com o valor vigente hoje
        medico.setValorConsulta(obterValorVigente(medico, LocalDate.now()));
        medicoRepository.update(medico);
        return novo;
    }

    /**
     * Registra o valor inicial no histórico ao cadastrar um novo médico.
     */
    @Transactional
    public void registrarValorInicial(Medico medico) {
        if (medico == null || medico.getId() == null) {
            return;
        }
        if (valorConsultaRepository.vigenteAberto(medico.getId()) == null) {
            ValorConsulta inicial = new ValorConsulta();
            inicial.setMedico(medico);
            inicial.setValor(medico.getValorConsulta() != null ? medico.getValorConsulta() : 0.0);
            inicial.setDataInicioVigencia(LocalDate.now());
            inicial.setDataFimVigencia(null);
            inicial.setDataCadastro(LocalDateTime.now());
            valorConsultaRepository.save(inicial);
        }
    }

    /**
     * Recupera o valor da consulta vigente para o médico na data informada.
     * Caso não exista histórico cobrindo a data, utiliza o valor atual cadastrado no médico.
     */
    public Double obterValorVigente(Medico medico, LocalDate data) {
        if (medico == null) {
            return 0.0;
        }
        LocalDate referencia = data != null ? data : LocalDate.now();
        if (medico.getId() != null) {
            ValorConsulta vigente = valorConsultaRepository.vigenteNaData(medico.getId(), referencia);
            if (vigente != null && vigente.getValor() != null) {
                return vigente.getValor();
            }
        }
        return medico.getValorConsulta() != null ? medico.getValorConsulta() : 0.0;
    }
}
