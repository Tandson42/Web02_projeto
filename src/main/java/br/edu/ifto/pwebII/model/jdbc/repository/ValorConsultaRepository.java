package br.edu.ifto.pwebII.model.jdbc.repository;

import br.edu.ifto.pwebII.model.entity.ValorConsulta;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Responsável pelo acesso aos dados do histórico de valores de consulta (ValorConsulta).
 * Segue o padrão da disciplina: EntityManager injetado via @PersistenceContext.
 */
@Repository
public class ValorConsultaRepository {

    @PersistenceContext
    private EntityManager em;

    public void save(ValorConsulta valorConsulta) {
        em.persist(valorConsulta);
    }

    public void update(ValorConsulta valorConsulta) {
        em.merge(valorConsulta);
    }

    public List<ValorConsulta> historicoPorMedico(Long idMedico) {
        return em.createQuery(
                        "select vc from ValorConsulta vc join fetch vc.medico "
                                + "where vc.medico.id = :idMedico "
                                + "order by vc.dataInicioVigencia desc, vc.id desc",
                        ValorConsulta.class)
                .setParameter("idMedico", idMedico)
                .getResultList();
    }

    public ValorConsulta vigenteAberto(Long idMedico) {
        List<ValorConsulta> lista = em.createQuery(
                        "select vc from ValorConsulta vc "
                                + "where vc.medico.id = :idMedico and vc.dataFimVigencia is null "
                                + "order by vc.dataInicioVigencia desc, vc.id desc",
                        ValorConsulta.class)
                .setParameter("idMedico", idMedico)
                .setMaxResults(1)
                .getResultList();
        return lista.isEmpty() ? null : lista.get(0);
    }

    public ValorConsulta vigenteNaData(Long idMedico, LocalDate data) {
        List<ValorConsulta> lista = em.createQuery(
                        "select vc from ValorConsulta vc "
                                + "where vc.medico.id = :idMedico "
                                + "and vc.dataInicioVigencia <= :data "
                                + "and (vc.dataFimVigencia is null or vc.dataFimVigencia >= :data) "
                                + "order by vc.dataInicioVigencia desc, vc.id desc",
                        ValorConsulta.class)
                .setParameter("idMedico", idMedico)
                .setParameter("data", data)
                .setMaxResults(1)
                .getResultList();
        return lista.isEmpty() ? null : lista.get(0);
    }

    public List<ValorConsulta> filtrar(Long idMedico, LocalDate dataInicio, LocalDate dataFim) {
        StringBuilder jpql = new StringBuilder("select vc from ValorConsulta vc join fetch vc.medico where 1=1");
        Map<String, Object> params = new HashMap<>();

        if (idMedico != null) {
            jpql.append(" and vc.medico.id = :idMedico");
            params.put("idMedico", idMedico);
        }
        if (dataInicio != null) {
            jpql.append(" and (vc.dataFimVigencia is null or vc.dataFimVigencia >= :dataInicio)");
            params.put("dataInicio", dataInicio);
        }
        if (dataFim != null) {
            jpql.append(" and vc.dataInicioVigencia <= :dataFim");
            params.put("dataFim", dataFim);
        }
        jpql.append(" order by vc.dataInicioVigencia desc, vc.id desc");

        TypedQuery<ValorConsulta> query = em.createQuery(jpql.toString(), ValorConsulta.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }
}
