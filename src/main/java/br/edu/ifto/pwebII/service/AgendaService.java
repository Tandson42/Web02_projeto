package br.edu.ifto.pwebII.service;

import br.edu.ifto.pwebII.model.entity.*;
import br.edu.ifto.pwebII.model.jdbc.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Centraliza as regras de negócio e transações de Agenda, Agendamento
 * e registro de Consulta após confirmação de presença.
 */
@Service
public class AgendaService {

    private final AgendaRepository agendaRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final ConsultaRepository consultaRepository;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;
    private final ValorConsultaService valorConsultaService;

    public AgendaService(AgendaRepository agendaRepository,
                         AgendamentoRepository agendamentoRepository,
                         ConsultaRepository consultaRepository,
                         MedicoRepository medicoRepository,
                         PacienteRepository pacienteRepository,
                         ValorConsultaService valorConsultaService) {
        this.agendaRepository = agendaRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.consultaRepository = consultaRepository;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
        this.valorConsultaService = valorConsultaService;
    }

    /**
     * Cadastra um novo horário disponível na agenda do médico, impedindo duplicidades.
     */
    @Transactional
    public void cadastrarHorario(Agenda agenda, BindingResult result) {
        Long idMedico = agenda.getMedico() != null ? agenda.getMedico().getId() : null;
        if (idMedico == null) {
            result.rejectValue("medico", "medico.obrigatorio", "Selecione um médico.");
        }
        if (result.hasErrors()) {
            return;
        }

        Medico medico = medicoRepository.medico(idMedico);
        if (medico == null) {
            result.rejectValue("medico", "medico.naoEncontrado", "Médico não encontrado.");
            return;
        }

        if (agenda.getDataHora() != null && agenda.getDataHora().isBefore(LocalDateTime.now())) {
            result.rejectValue("data", "agenda.passado",
                    "Não é possível cadastrar um horário em data ou hora no passado.");
            return;
        }

        if (agenda.isDomingo()) {
            result.rejectValue("data", "agenda.domingo",
                    "Não é possível cadastrar horários disponíveis aos domingos.");
            return;
        }

        if (agendaRepository.existeHorarioDuplicado(medico.getId(), agenda.getData(), agenda.getHorario())) {
            result.rejectValue("horario", "agenda.duplicada",
                    "Este médico já possui um horário cadastrado para esta data e horário.");
            return;
        }

        agenda.setMedico(medico);
        agenda.setStatus(StatusAgenda.DISPONIVEL);
        agendaRepository.save(agenda);
    }

    public record ResultadoLote(int criados, int ignoradosDuplicados, int ignoradosInvalidos) {}

    /**
     * Cadastra múltiplos horários disponíveis em lote para o médico informado,
     * ignorando domingos, datas/horas no passado e horários duplicados.
     */
    @Transactional
    public ResultadoLote cadastrarHorariosEmLote(Long idMedico, List<LocalDate> datas, List<LocalTime> horarios) {
        if (idMedico == null) {
            throw new IllegalArgumentException("Selecione um médico.");
        }
        Medico medico = medicoRepository.medico(idMedico);
        if (medico == null) {
            throw new IllegalArgumentException("Médico não encontrado.");
        }
        if (datas == null || datas.isEmpty() || horarios == null || horarios.isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos uma data e um horário.");
        }

        Set<LocalDate> datasUnicas = new LinkedHashSet<>(datas);
        Set<LocalTime> horariosUnicos = new LinkedHashSet<>(horarios);
        LocalDateTime agora = LocalDateTime.now();

        int criados = 0;
        int duplicados = 0;
        int invalidos = 0;

        for (LocalDate data : datasUnicas) {
            for (LocalTime horario : horariosUnicos) {
                if (data == null || horario == null
                        || data.getDayOfWeek() == DayOfWeek.SUNDAY
                        || LocalDateTime.of(data, horario).isBefore(agora)) {
                    invalidos++;
                    continue;
                }
                if (agendaRepository.existeHorarioDuplicado(medico.getId(), data, horario)) {
                    duplicados++;
                    continue;
                }
                Agenda agenda = new Agenda();
                agenda.setMedico(medico);
                agenda.setData(data);
                agenda.setHorario(horario);
                agenda.setStatus(StatusAgenda.DISPONIVEL);
                agendaRepository.save(agenda);
                criados++;
            }
        }

        return new ResultadoLote(criados, duplicados, invalidos);
    }

    /**
     * Remove um horário da agenda somente se estiver disponível e sem histórico de agendamentos.
     */
    @Transactional
    public void removerHorario(Long idAgenda, Medico medicoRestrito) {
        Agenda agenda = agendaRepository.agenda(idAgenda);
        if (agenda == null) {
            throw new IllegalArgumentException("Horário não encontrado na agenda.");
        }
        if (medicoRestrito != null && !agenda.getMedico().getId().equals(medicoRestrito.getId())) {
            throw new IllegalStateException("Você só pode remover horários da sua própria agenda.");
        }
        if (!agenda.isDisponivel()) {
            throw new IllegalStateException("Não é possível remover um horário que já está agendado.");
        }
        if (agendamentoRepository.existeHistoricoParaAgenda(idAgenda)) {
            throw new IllegalStateException("Este horário possui histórico de agendamentos e não pode ser removido.");
        }
        agendaRepository.remove(idAgenda);
    }

    /**
     * Reserva um horário disponível da agenda para um paciente e atualiza a agenda para AGENDADO.
     * Não cria Consulta — a consulta só é registrada após confirmação de presença pela clínica.
     */
    @Transactional
    public Agendamento agendar(Long idAgenda, Long idPaciente) {
        Agenda agenda = agendaRepository.agenda(idAgenda);
        if (agenda == null) {
            throw new IllegalArgumentException("Horário da agenda não encontrado.");
        }
        if (!agenda.isDisponivel() || agendamentoRepository.existeAgendamentoAtivoParaAgenda(idAgenda)) {
            throw new IllegalStateException("Este horário já está ocupado ou indisponível para agendamento.");
        }
        if (agenda.getDataHora() != null && agenda.getDataHora().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("Não é possível agendar um horário que já passou.");
        }
        if (agenda.isDomingo()) {
            throw new IllegalStateException("Não é possível agendar consultas aos domingos.");
        }

        Paciente paciente = pacienteRepository.paciente(idPaciente);
        if (paciente == null) {
            throw new IllegalArgumentException("Paciente não encontrado.");
        }

        Agendamento agendamento = new Agendamento();
        agendamento.setAgenda(agenda);
        agendamento.setPaciente(paciente);
        agendamento.setStatus(StatusAgendamento.AGENDADO);
        agendamento.setDataAgendamento(LocalDateTime.now());
        // Congela o valor vigente da consulta do médico na data do horário agendado
        Double valorConsultaMedico = valorConsultaService.obterValorVigente(agenda.getMedico(), agenda.getData());
        agendamento.setValor(valorConsultaMedico != null ? valorConsultaMedico : 0.0);

        agenda.setStatus(StatusAgenda.AGENDADO);

        agendaRepository.update(agenda);
        agendamentoRepository.save(agendamento);
        return agendamento;
    }

    /**
     * Confirma a presença do paciente na clínica, registra a Consulta vinculada ao
     * Agendamento usando o valor congelado na reserva e atualiza o status para REALIZADO.
     */
    @Transactional
    public Consulta confirmarPresenca(Long idAgendamento, String observacao) {
        Agendamento agendamento = agendamentoRepository.agendamento(idAgendamento);
        if (agendamento == null) {
            throw new IllegalArgumentException("Agendamento não encontrado.");
        }
        if (agendamento.getStatus() != StatusAgendamento.AGENDADO) {
            throw new IllegalStateException("Somente agendamentos com situação AGENDADO podem ter a presença confirmada.");
        }
        if (agendamento.getConsulta() != null) {
            throw new IllegalStateException("Já existe uma consulta registrada para este agendamento.");
        }

        Consulta consulta = new Consulta();
        consulta.setAgendamento(agendamento);
        consulta.setPaciente(agendamento.getPaciente());
        consulta.setMedico(agendamento.getAgenda().getMedico());
        consulta.setData(agendamento.getAgenda().getDataHora());
        consulta.setValor(agendamento.getValor() != null ? agendamento.getValor() : 0.0);
        consulta.setObservacao(observacao != null && !observacao.isBlank()
                ? observacao.trim()
                : "Consulta registrada após confirmação de presença.");

        agendamento.setStatus(StatusAgendamento.REALIZADO);

        consultaRepository.save(consulta);
        agendamentoRepository.update(agendamento);
        return consulta;
    }

    /**
     * Cancela um agendamento existente, atualiza seu status para CANCELADO e
     * libera o horário na Agenda (status DISPONIVEL) para que possa ser reservado novamente.
     */
    @Transactional
    public void cancelarAgendamento(Long idAgendamento, Paciente pacienteRestrito) {
        Agendamento agendamento = agendamentoRepository.agendamento(idAgendamento);
        if (agendamento == null) {
            throw new IllegalArgumentException("Agendamento não encontrado.");
        }
        if (pacienteRestrito != null && !agendamento.getPaciente().getId().equals(pacienteRestrito.getId())) {
            throw new IllegalStateException("Você só pode cancelar os seus próprios agendamentos.");
        }
        if (agendamento.getStatus() != StatusAgendamento.AGENDADO) {
            throw new IllegalStateException("Somente agendamentos com situação AGENDADO podem ser cancelados.");
        }

        agendamento.setStatus(StatusAgendamento.CANCELADO);
        Agenda agenda = agendamento.getAgenda();
        agenda.setStatus(StatusAgenda.DISPONIVEL);

        agendamentoRepository.update(agendamento);
        agendaRepository.update(agenda);
    }
}
