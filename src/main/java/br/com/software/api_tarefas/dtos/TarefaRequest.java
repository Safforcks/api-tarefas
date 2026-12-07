package br.com.software.api_tarefas.dtos;

import java.time.LocalDate;
import java.time.LocalTime;

public record TarefaRequest(
        String nome,
        LocalDate data,
        LocalTime hora,
        String categoria,
        String prioridade,
        String usuario
) {
}
