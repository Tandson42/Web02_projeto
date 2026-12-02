package br.edu.ifto.pwebII.model.jdbc.repository;

import br.edu.ifto.pwebII.model.entity.Consulta;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Responsável pelo acesso aos dados da entidade Consulta.
 * Segue o padrão da disciplina: EntityManager injetado via @PersistenceContext.
 */
@Repository
public class ConsultaRepository {

    @PersistenceContext
    private EntityManager em;

    public void save(Consulta consulta) {
        em.persist(consulta);
    }

    public Consulta consulta(Long id) {
        return em.find(Consulta.class, id);
    }

    public List<Consulta> consultas() {
        return em.createQuery(
                "select c from Consulta c " +
                        "join fetch c.paciente " +
                        "join fetch c.medico " +
                        "left join fetch c.agendamento " +
                        "order by c.data desc",
                Consulta.class).getResultList();
    }

    public List<Consulta> filtrar(Long idMedico, String termo, LocalDate dataInicio, LocalDate dataFim) {
        StringBuilder jpql = new StringBuilder(
                "select c from Consulta c " +
                        "join fetch c.paciente p " +
                        "join fetch c.medico m " +
                        "left join fetch c.agendamento " +
                        "where 1=1");
        Map<String, Object> params = new HashMap<>();
        if (idMedico != null) {
            jpql.append(" and m.id = :idMedico");
            params.put("idMedico", idMedico);
        }
        if (termo != null && !termo.isBlank()) {
            jpql.append(" and (lower(p.nome) like :q or lower(m.nome) like :q or lower(coalesce(c.observacao, '')) like :q)");
            params.put("q", "%" + termo.trim().toLowerCase() + "%");
        }
        if (dataInicio != null) {
            jpql.append(" and c.data >= :dataInicio");
            params.put("dataInicio", dataInicio.atStartOfDay());
        }
        if (dataFim != null) {
            jpql.append(" and c.data <= :dataFim");
            params.put("dataFim", dataFim.atTime(LocalTime.MAX));
        }
        jpql.append(" order by c.data desc");
        TypedQuery<Consulta> query = em.createQuery(jpql.toString(), Consulta.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    public void remove(Long id) {
        Consulta c = em.find(Consulta.class, id);
        em.remove(c);
    }

    public void update(Consulta consulta) {
        em.merge(consulta);
    }
}
