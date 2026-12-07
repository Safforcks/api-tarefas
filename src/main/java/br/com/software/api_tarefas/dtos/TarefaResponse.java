package br.com.software.api_tarefas.dtos;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record TarefaResponse(
        UUID id,
        String nome,
        LocalDate data,
        LocalTime hora,
        String prioridade,
        String categoria,
        String usuario,
        Boolean finalizado
) {
}
