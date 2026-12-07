package br.com.software.api_tarefas.controllers;

import br.com.software.api_tarefas.dtos.TarefaRequest;
import br.com.software.api_tarefas.services.TarefaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tarefas")
public class TarefaController {

    @Autowired
    private TarefaService tarefaService;

    @PostMapping()
    public ResponseEntity<?> post(@RequestBody TarefaRequest request) {
        try {
            var response = tarefaService.inserir(request);
            // HTTP 201 - CREATED
            return ResponseEntity.status(201).body(response);
        } catch (Exception e) {
            // HTTP 500 - INTERNAL SERVER ERROR
            return ResponseEntity.status(500).body(e.getMessage());
        }
    }

    @PutMapping("{id}")
    public ResponseEntity<?> put(@PathVariable UUID id, @RequestBody TarefaRequest request) {
        try {
            var response = tarefaService.alterar(id, request);
            // HTTP 200 - OK
            return ResponseEntity.status(200).body(response);
        } catch (Exception e) {
            // HTTP 500 - INTERNAL SERVER ERROR
            return ResponseEntity.status(500).body(e.getMessage());
        }
    }

    @PatchMapping("{id}")
    public ResponseEntity<?> put(@PathVariable UUID id, @RequestBody Boolean finalizado) {
        try {
            var response = tarefaService.finalizar(id, finalizado);
            // HTTP 200 - OK
            return ResponseEntity.status(200).body(response);
        } catch (Exception e) {
            // HTTP 500 - INTERNAL SERVER ERROR
            return ResponseEntity.status(500).body(e.getMessage());
        }
    }

    @DeleteMapping("{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        try {
            var response = tarefaService.excluir(id);
            // HTTP 200 - OK
            return ResponseEntity.status(200).body(response);
        } catch (Exception e) {
            // HTTP 500 - INTERNAL SERVER ERROR
            return ResponseEntity.status(500).body(e.getMessage());
        }
    }
}
