package br.com.software.api_tarefas.services;

import br.com.software.api_tarefas.dtos.TarefaRequest;
import br.com.software.api_tarefas.dtos.TarefaResponse;
import br.com.software.api_tarefas.entities.Tarefa;
import br.com.software.api_tarefas.enums.Categoria;
import br.com.software.api_tarefas.enums.Prioridade;
import br.com.software.api_tarefas.repositories.TarefaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class TarefaService {

    @Autowired
    private TarefaRepository tarefaRepository;

    // Método para inserir uma nova tarefa
    public TarefaResponse inserir(TarefaRequest request) {
        // Criando um objeto da classe de entidade
        var tarefa = new Tarefa();

        tarefa.setNome(request.nome());
        tarefa.setData(request.data());
        tarefa.setHora(request.hora());
        tarefa.setPrioridade(Prioridade.valueOf(request.prioridade()));
        tarefa.setCategoria(Categoria.valueOf(request.categoria()));
        tarefa.setUsuario(request.usuario());
        tarefa.setFinalizado(false);

        // Salvar a tarefa no banco de dados
        tarefaRepository.save(tarefa);

        // Retornar os dados da tarefa (Response)
        return toResponse(tarefa);
    }

    // Método para atualizar uma tarefa já existente
    public TarefaResponse alterar(UUID id, TarefaRequest request) {
        // Procurando a tarefa no banco de dados atráves do ID informado
        var tarefa = tarefaRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Tarefa não encontrada para edição."));

        tarefa.setNome(request.nome());
        tarefa.setData(request.data());
        tarefa.setHora(request.hora());
        tarefa.setPrioridade(Prioridade.valueOf(request.prioridade()));
        tarefa.setCategoria(Categoria.valueOf(request.categoria()));
        tarefa.setUsuario(request.usuario());

        // Salvar a tarefa no banco de dados
        tarefaRepository.save(tarefa);

        // Retornar os dados da tarefa (Response)
        return toResponse(tarefa);
    }

    // Método para alterar o status de finalizado uma tarefa já existente
    public TarefaResponse finalizar(UUID id, Boolean finalizado) {
        // Procurando a tarefa no banco de dados atráves do ID informado
        var tarefa = tarefaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Tarefa não encontrada para finalizar."));

        // Alterar o status de finalizado
        tarefa.setFinalizado(finalizado);

        // Salvar a tarefa no banco de dados
        tarefaRepository.save(tarefa);

        // Retornar os dados da tarefa (Response)
        return toResponse(tarefa);
    }

    // Método para excluir uma tarefa já existente
    public TarefaResponse excluir(UUID id) {
        // Procurando a tarefa no banco de dados atráves do ID informado
        var tarefa = tarefaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Tarefa não encontrada para exclusão."));

        // Excluir a tarefa no banco de dados
        tarefaRepository.delete(tarefa);

        // Retornar os dados da tarefa (Response)
        return toResponse(tarefa);
    }

    // Método para consultar tarefas por período de datas e com paginação
    public Page<TarefaResponse> consultar(LocalDate dataInicio, LocalDate dataFim, int pagina, int tamanho) {
        // Regra: só permitir tamanho até 25 registros por consulta
        if (tamanho > 25) {
            throw new IllegalArgumentException("A quantidade máxima de registros por página é de 25.");
        }

        // Regra: a data de ínicio deve ser menor ou igual da data de fim
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("Período de datas inválio.");
        }

        // Configurar a paginação
        var paginacao = PageRequest.of(pagina, tamanho);

        // Consultar as tarefas no banco de dados (repositório)
        var tarefas = tarefaRepository.findByDatas(dataInicio, dataFim, paginacao);

        return tarefas.map(this::toResponse);
    }

    // Método privado auxiliar para copiar os dados da entidade
    // Tarefa para um objeto do RECORD TarefaResponse
    private TarefaResponse toResponse(Tarefa tarefa) {
        return new TarefaResponse(
                tarefa.getId(),
                tarefa.getNome(),
                tarefa.getData(),
                tarefa.getHora(),
                tarefa.getPrioridade().toString(),
                tarefa.getCategoria().toString(),
                tarefa.getUsuario(),
                tarefa.isFinalizado()
        );
    }
}
