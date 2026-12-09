package br.com.software.api_tarefas.repositories;

import br.com.software.api_tarefas.entities.Tarefa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.UUID;

@Repository
public interface TarefaRepository extends JpaRepository<Tarefa, UUID> {
    // Método usando a linguagem JPQL - Java Persistence Query Langiage para fazer uma consulta para retornar tarefas por data
    @Query("""
                SELECT t FROM Tarefa t
                WHERE t.data BETWEEN :dtMin AND :dtMax
                ORDER BY t.data ASC, t.hora ASC
           """)
    Page<Tarefa> findByDatas(
            @Param("dtMin") LocalDate dataInicio,
            @Param("dtMax") LocalDate dataFim,
            Pageable pageable
            );

}
