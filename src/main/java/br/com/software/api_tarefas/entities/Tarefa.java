package br.com.software.api_tarefas.entities;

import br.com.software.api_tarefas.enums.Categoria;
import br.com.software.api_tarefas.enums.Prioridade;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "tarefas")
@Data
public class Tarefa {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column
    private UUID id;

    @Column(length = 150, nullable = false)
    private String nome;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private LocalTime hora;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Prioridade prioridade;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private Categoria categoria;

    @Column(length = 50, nullable = false)
    private String usuario;

    @Column(nullable = false)
    private boolean finalizado;
}
