package br.edu.ifto.pwebII;

import br.edu.ifto.pwebII.model.entity.Consulta;
import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.Paciente;
import br.edu.ifto.pwebII.model.entity.ValorConsulta;
import br.edu.ifto.pwebII.model.jdbc.repository.ConsultaRepository;
import br.edu.ifto.pwebII.model.jdbc.repository.MedicoRepository;
import br.edu.ifto.pwebII.model.jdbc.repository.PacienteRepository;
import br.edu.ifto.pwebII.model.jdbc.repository.ValorConsultaRepository;
import br.edu.ifto.pwebII.service.ValorConsultaService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ValorConsultaTests {

    @Autowired
    private ValorConsultaService valorConsultaService;

    @Autowired
    private ValorConsultaRepository valorConsultaRepository;

    @Autowired
    private MedicoRepository medicoRepository;

    @Autowired
    private PacienteRepository pacienteRepository;

    @Autowired
    private ConsultaRepository consultaRepository;

    @Test
    void deveManterHistoricoVigenciasERecuperarValorPorDataSemAlterarConsultasAnteriores() {
        Medico medico = medicoRepository.medico(3L); // Dr. Carlos Lima (vigência inicial em 2026-01-01 = 250.00)
        Paciente paciente = pacienteRepository.paciente(1L);
        assertNotNull(medico);
        assertNotNull(paciente);

        // Registra reajuste para abril/2026 (R$ 300,00) e julho/2026 (R$ 350,00)
        valorConsultaService.registrarNovoValor(medico, 300.00, LocalDate.of(2026, 4, 1));
        valorConsultaService.registrarNovoValor(medico, 350.00, LocalDate.of(2026, 7, 1));

        List<ValorConsulta> historico = valorConsultaRepository.historicoPorMedico(medico.getId());
        assertEquals(3, historico.size());

        // Vigência mais recente: julho em diante (350.00, dataFimVigencia == null)
        ValorConsulta julEmDiante = historico.get(0);
        assertEquals(350.00, julEmDiante.getValor());
        assertEquals(LocalDate.of(2026, 7, 1), julEmDiante.getDataInicioVigencia());
        assertNull(julEmDiante.getDataFimVigencia());

        // Vigência intermediária: abril a junho (300.00)
        ValorConsulta abrAJun = historico.get(1);
        assertEquals(300.00, abrAJun.getValor());
        assertEquals(LocalDate.of(2026, 4, 1), abrAJun.getDataInicioVigencia());
        assertEquals(LocalDate.of(2026, 6, 30), abrAJun.getDataFimVigencia());

        // Vigência inicial preservada: janeiro a março (250.00)
        ValorConsulta janAMar = historico.get(2);
        assertEquals(250.00, janAMar.getValor());
        assertEquals(LocalDate.of(2026, 1, 1), janAMar.getDataInicioVigencia());
        assertEquals(LocalDate.of(2026, 3, 31), janAMar.getDataFimVigencia());

        // Consulta registrada em fevereiro deve receber R$ 250,00; em maio R$ 300,00; em agosto R$ 350,00
        assertEquals(250.00, valorConsultaService.obterValorVigente(medico, LocalDate.of(2026, 2, 15)));
        assertEquals(300.00, valorConsultaService.obterValorVigente(medico, LocalDate.of(2026, 5, 10)));
        assertEquals(350.00, valorConsultaService.obterValorVigente(medico, LocalDate.of(2026, 8, 20)));

        // Salva consulta em fevereiro com o valor vigente daquela data
        Consulta consultaFev = new Consulta();
        consultaFev.setPaciente(paciente);
        consultaFev.setMedico(medico);
        consultaFev.setData(LocalDateTime.of(2026, 2, 15, 10, 0));
        consultaFev.setValor(valorConsultaService.obterValorVigente(medico, consultaFev.getData().toLocalDate()));
        consultaFev.setObservacao("Consulta em fevereiro");
        consultaRepository.save(consultaFev);

        // Novo reajuste posterior para R$ 500,00 em outubro não altera a consulta de fevereiro
        valorConsultaService.registrarNovoValor(medico, 500.00, LocalDate.of(2026, 10, 1));
        Consulta consultaRecarregada = consultaRepository.consulta(consultaFev.getId());
        assertEquals(250.00, consultaRecarregada.getValor());

        // Filtro por médico e período
        List<ValorConsulta> filtradosAbril = valorConsultaRepository.filtrar(
                medico.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30));
        assertEquals(1, filtradosAbril.size());
        assertEquals(300.00, filtradosAbril.get(0).getValor());

        // Impede cadastrar vigência retroativa anterior à vigência atual
        assertThrows(IllegalArgumentException.class,
                () -> valorConsultaService.registrarNovoValor(medico, 180.00, LocalDate.of(2026, 9, 1)));
    }
}
