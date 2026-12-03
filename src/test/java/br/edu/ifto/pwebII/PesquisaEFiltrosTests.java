package br.edu.ifto.pwebII;

import br.edu.ifto.pwebII.model.entity.*;
import br.edu.ifto.pwebII.model.jdbc.repository.*;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class PesquisaEFiltrosTests {

    @Autowired
    private PacienteRepository pacienteRepository;

    @Autowired
    private MedicoRepository medicoRepository;

    @Autowired
    private AgendaRepository agendaRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private ConsultaRepository consultaRepository;

    @Test
    void deveFiltrarPacientesMedicosHorariosAgendamentosEConsultas() {
        // Pacientes (Maria Silva e João Souza no import.sql)
        List<Paciente> pacientesMaria = pacienteRepository.buscar("maria");
        assertEquals(1, pacientesMaria.size());
        assertEquals("Maria Silva", pacientesMaria.get(0).getNome());

        // Médicos (Dr. Carlos Lima CRM-12345 e Dra. Ana Costa CRM-54321)
        List<Medico> medicosCrm = medicoRepository.buscar("54321");
        assertEquals(1, medicosCrm.size());
        assertEquals("Dra. Ana Costa", medicosCrm.get(0).getNome());

        // Horários da Agenda (filtrar por médico 3 e status DISPONIVEL)
        List<Agenda> agendasDisponiveisCarlos = agendaRepository.filtrar(
                3L, StatusAgenda.DISPONIVEL, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 25));
        assertFalse(agendasDisponiveisCarlos.isEmpty());
        assertTrue(agendasDisponiveisCarlos.stream()
                .allMatch(a -> a.getMedico().getId().equals(3L) && a.getStatus() == StatusAgenda.DISPONIVEL));

        // Agendamentos (Maria Silva com Dr. Carlos)
        List<Agendamento> agendamentosMaria = agendamentoRepository.filtrar(
                3L, null, "maria", StatusAgendamento.AGENDADO, null, null);
        assertFalse(agendamentosMaria.isEmpty());
        assertTrue(agendamentosMaria.stream().allMatch(ag -> ag.getPaciente().getNome().contains("Maria")));

        // Consultas (filtrar por texto e período)
        List<Consulta> consultasRotina = consultaRepository.filtrar(
                3L, "rotina", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        assertFalse(consultasRotina.isEmpty());
        assertTrue(consultasRotina.stream().allMatch(c -> c.getMedico().getId().equals(3L)));
    }
}
