package br.com.software.api_tarefas.controllers;

import br.com.software.api_tarefas.dtos.TarefaRequest;
import br.com.software.api_tarefas.services.TarefaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
