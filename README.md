# API de Tarefas

API REST para cadastrar, consultar, editar, finalizar, reabrir e excluir tarefas do sistema Web Agenda. Desenvolvida em Java com Spring Boot, utiliza PostgreSQL para persistência e exige autenticação JWT nas operações de tarefas.

| Repositório | Responsabilidade |
| --- | --- |
| [api-tarefas](https://github.com/Safforcks/api-tarefas) | Gerencia as tarefas, valida os tokens e acessa o PostgreSQL. |
| [api-autenticacao](https://github.com/Safforcks/api-autenticacao) | Cadastra usuários, confere credenciais e emite os tokens JWT. |
| [web-agenda](https://github.com/Safforcks/web-agenda) | Apresenta a interface, mantém a sessão no navegador e consome as duas APIs. |

**Escopo dos dados:** os endpoints exigem autenticação, mas a consulta atual filtra somente pelo período de datas. As operações por UUID também não verificam o proprietário do registro. Assim, as tarefas são compartilhadas entre usuários autenticados; o campo `usuario` guarda o texto enviado pelo cliente, normalmente o e-mail da sessão.

Este documento descreve o comportamento implementado no código, incluindo contratos HTTP, regras, banco de dados, configuração e execução.

## Sumário

- [Objetivo e funcionalidades](#objetivo-e-funcionalidades)
- [Arquitetura e organização](#arquitetura-e-organização)
- [Tecnologias e versões](#tecnologias-e-versões)
- [Modelo e regras das tarefas](#modelo-e-regras-das-tarefas)
- [Autenticação e segurança das requisições](#autenticação-e-segurança-das-requisições)
- [Endpoints e exemplos](#endpoints-e-exemplos)
- [Consulta por período e paginação](#consulta-por-período-e-paginação)
- [Respostas e tratamento de erros](#respostas-e-tratamento-de-erros)
- [Banco de dados PostgreSQL](#banco-de-dados-postgresql)
- [Configuração da aplicação](#configuração-da-aplicação)
- [Infraestrutura Docker](#infraestrutura-docker)
- [Como executar](#como-executar)
- [Integração com o Web Agenda](#integração-com-o-web-agenda)
- [Testes e verificação manual](#testes-e-verificação-manual)
- [Swagger e OpenAPI](#swagger-e-openapi)
- [Consultas administrativas e diagnóstico](#consultas-administrativas-e-diagnóstico)
- [Telas da integração](#telas-da-integração)
- [Fontes e referências](#fontes-e-referências)

## Objetivo e funcionalidades

A API mantém os dados de agenda e disponibiliza operações HTTP utilizadas pelo front-end.

| Operação | Comportamento |
| --- | --- |
| Cadastrar | Persiste uma tarefa com UUID gerado e situação inicial pendente. |
| Consultar | Retorna uma página de tarefas de um período, incluindo as duas datas-limite. |
| Editar | Atualiza nome, data, hora, categoria, prioridade e usuário pelo UUID. |
| Finalizar | Define `finalizado = true`, mantendo o registro na agenda. |
| Reabrir | Define `finalizado = false`. |
| Excluir | Remove fisicamente a tarefa e devolve seus dados na resposta. |
| Validar acesso | Confere o JWT antes de executar as operações protegidas. |
| Fornecer dados ao dashboard | Devolve as páginas utilizadas pelo Angular para calcular os indicadores. |

Não há endpoint específico de estatísticas ou consulta individual com `GET /api/v1/tarefas/{id}`. A consulta disponível é por período de datas.

## Arquitetura e organização

### Fluxo entre os componentes

```mermaid
sequenceDiagram
    participant Web as Web Agenda
    participant Auth as API de autenticação
    participant API as API de tarefas
    participant Banco as Banco de tarefas
    Web->>Auth: Autenticar credenciais
    Auth-->>Web: Retornar accessToken
    Web->>API: Enviar operação com Bearer token
    API->>API: Validar assinatura e expiração
    API->>Banco: Consultar ou persistir
    Banco-->>API: Dados da operação
    API-->>Web: Resposta HTTP
```

O front-end transporta o token entre as duas APIs. A API de tarefas valida o JWT localmente com a chave configurada em `jwt.secret`; não há chamada HTTP à API de autenticação a cada operação.

### Responsabilidades internas

| Componente | Responsabilidade |
| --- | --- |
| Filtro de segurança | Exige autenticação e valida o Bearer token antes do controller. |
| Controller | Recebe os parâmetros/corpos, chama o serviço e define as respostas HTTP. |
| DTOs | Definem os campos dos pedidos e das respostas. |
| Serviço | Aplica regras de cadastro, alteração, situação, exclusão e consulta. |
| Repositório | Executa a persistência JPA e a consulta paginada em JPQL. |
| Entidade | Mapeia a tabela de tarefas e suas restrições. |

O repositório estende `JpaRepository<Tarefa, UUID>`. Hibernate executa a persistência por meio do driver JDBC PostgreSQL. O projeto utiliza Spring Data JPA; a string JDBC na configuração identifica a conexão usada por essa infraestrutura.

### Arquivos principais

O pacote da aplicação é `br.com.software.api_tarefas`.

| Arquivo/local | Função |
| --- | --- |
| [ApiTarefasApplication.java](src/main/java/br/com/software/api_tarefas/ApiTarefasApplication.java) | Inicializa o Spring Boot. |
| [controllers/TarefaController.java](src/main/java/br/com/software/api_tarefas/controllers/TarefaController.java) | Declara as cinco operações HTTP. |
| [services/TarefaService.java](src/main/java/br/com/software/api_tarefas/services/TarefaService.java) | Implementa as regras e converte entidades para respostas. |
| [repositories/TarefaRepository.java](src/main/java/br/com/software/api_tarefas/repositories/TarefaRepository.java) | Persistência e consulta por período. |
| [entities/Tarefa.java](src/main/java/br/com/software/api_tarefas/entities/Tarefa.java) | Mapeamento da tabela `tarefas`. |
| [dtos/TarefaRequest.java](src/main/java/br/com/software/api_tarefas/dtos/TarefaRequest.java) | Corpo utilizado no cadastro e na edição. |
| [dtos/TarefaResponse.java](src/main/java/br/com/software/api_tarefas/dtos/TarefaResponse.java) | Dados públicos retornados pelas operações. |
| [enums/Categoria.java](src/main/java/br/com/software/api_tarefas/enums/Categoria.java) | Categorias aceitas. |
| [enums/Prioridade.java](src/main/java/br/com/software/api_tarefas/enums/Prioridade.java) | Prioridades aceitas. |
| [config/SecurityConfig.java](src/main/java/br/com/software/api_tarefas/config/SecurityConfig.java) | Filtros HTTP e decoder JWT. |
| [config/CorsConfig.java](src/main/java/br/com/software/api_tarefas/config/CorsConfig.java) | Origem e métodos permitidos para o navegador. |
| [config/SwaggerConfig.java](src/main/java/br/com/software/api_tarefas/config/SwaggerConfig.java) | Metadados OpenAPI. |
| [application.yaml](src/main/resources/application.yaml) | Porta, conexão, JPA, JWT e CORS. |
| [Dockerfile](Dockerfile) e [docker-compose.yml](docker-compose.yml) | Compilação e execução em contêineres. |
| [pom.xml](pom.xml) | Dependências e plugins Maven. |
| [ApiTarefasApplicationTests.java](src/test/java/br/com/software/api_tarefas/ApiTarefasApplicationTests.java) | Teste de carregamento do contexto Spring. |

## Tecnologias e versões

As versões foram consultadas nos arquivos versionados do projeto.

| Tecnologia | Versão/configuração | Uso |
| --- | --- | --- |
| Java | 21 | Linguagem e execução da aplicação. |
| Spring Boot | 4.2.0 | Inicialização e configuração. |
| Spring Web MVC | `spring-boot-starter-webmvc` | Endpoints HTTP e JSON. |
| Spring Data JPA | `spring-boot-starter-data-jpa` | Repositório e persistência de entidades. |
| Hibernate | Gerenciado pelo Spring Boot | Mapeamento relacional e esquema do banco. |
| Spring Security | `spring-boot-starter-security` | Controle de acesso às requisições. |
| OAuth2 Resource Server | `spring-boot-starter-oauth2-resource-server` | Integração do Bearer token com a autenticação Spring. |
| JJWT | 0.9.1 | Validação dos tokens no decoder customizado. |
| JAXB API | 2.3.1 | Dependência declarada no projeto. |
| PostgreSQL | Imagem `postgres:16` | Armazenamento das tarefas. |
| Driver PostgreSQL | Versão gerenciada pelo Spring Boot | Conexão JDBC. |
| Lombok | Versão gerenciada pelo Spring Boot | Métodos da entidade com `@Data`. |
| springdoc-openapi | 3.2.1 | OpenAPI e Swagger UI. |
| Maven Wrapper | Wrapper 3.3.4; distribuição Maven 3.10.2 | Build pela configuração versionada. |
| Docker build | `maven:3.9-eclipse-temurin-21` | Compilação da imagem. |
| Docker runtime | `eclipse-temurin:21-jre` | Execução do JAR. |
| pgAdmin | Imagem `dpage/pgadmin4:9` | Administração visual do PostgreSQL. |

## Modelo e regras das tarefas

### Campos

| Campo | Tipo no Java | Regra atual |
| --- | --- | --- |
| `id` | `UUID` | Chave primária gerada pela persistência. |
| `nome` | `String` | Coluna obrigatória, até 150 caracteres. |
| `data` | `LocalDate` | Coluna obrigatória; data em `AAAA-MM-DD`. |
| `hora` | `LocalTime` | Coluna obrigatória; o formulário envia `HH:mm`. |
| `prioridade` | `Prioridade` | Enum obrigatório, persistido como string, até 20 caracteres. |
| `categoria` | `Categoria` | Enum obrigatório, persistido como string, até 10 caracteres. |
| `usuario` | `String` | Coluna obrigatória, até 50 caracteres. |
| `finalizado` | `boolean` | Coluna obrigatória; o cadastro define `false`. |

Data e hora são representadas separadamente por `LocalDate` e `LocalTime`, sem offset de fuso horário nesses campos.

### Categorias e prioridades

| Classificação | Valores aceitos |
| --- | --- |
| Categoria | `TRABALHO`, `ESTUDO`, `LAZER`, `FAMILIA`, `SAUDE`, `VIAGENS`, `OUTROS` |
| Prioridade | `BAIXA`, `MEDIA`, `ALTA` |

O serviço executa `Categoria.valueOf` e `Prioridade.valueOf`. Os valores precisam corresponder exatamente aos enums, em maiúsculas e sem acentos.

### Cadastro e edição

- O cadastro gera o UUID e define a situação como pendente.
- O `TarefaRequest` contém nome, data, hora, categoria, prioridade e usuário.
- O cliente não define `finalizado` por esse DTO.
- A edição localiza a tarefa pelo UUID da URL e substitui os seis campos do pedido.
- A edição mantém o UUID e o estado atual de `finalizado`.
- Não há regra que impeça datas passadas, nomes repetidos ou tarefas no mesmo dia e horário.

O DTO não possui anotações de Bean Validation, e o controller não usa `@Valid`. As restrições `nullable = false` e os comprimentos das colunas são mapeamentos de persistência. Uma string vazia, por exemplo, não é o mesmo que um valor `null` para a restrição do banco.

### Finalização e exclusão

| Ação | Efeito |
| --- | --- |
| Finalizar | Define `finalizado = true`; a tarefa permanece no banco e nas consultas. |
| Reabrir | Define `finalizado = false`. |
| Excluir | Executa `repository.delete` e remove fisicamente o registro. |

A operação de situação recebe o próprio booleano no corpo do `PATCH`. A exclusão não utiliza campo de inativação, lixeira ou exclusão lógica.

### Campo usuário e escopo compartilhado

O serviço aceita `usuario` do corpo recebido e o grava no cadastro ou na edição. Ele não substitui esse valor pelo `sub` do JWT nem verifica se os dois correspondem.

A consulta por período não contém filtro de usuário. Edição, finalização e exclusão buscam somente pelo UUID. Um token aceito permite operar nesse escopo compartilhado.

O campo `usuario` tem limite de 50 caracteres. No projeto de autenticação, o e-mail é mapeado com até 100 caracteres; esses limites são diferentes nos modelos atuais.

## Autenticação e segurança das requisições

### Obter o token

A emissão do token pertence à [api-autenticacao](https://github.com/Safforcks/api-autenticacao#readme). Com uma conta já cadastrada, envie as credenciais:

```bash
curl -i -X POST http://localhost:8082/api/v1/usuario/autenticar \
  -H 'Content-Type: application/json' \
  -d '{"email":"ana@example.com","senha":"Agenda123!"}'
```

Os dados são fictícios. Copie o `accessToken` real retornado pela autenticação e envie-o nas chamadas de tarefas:

```http
Authorization: Bearer SEU_TOKEN_JWT
```

`SEU_TOKEN_JWT` é um marcador nos exemplos e não constitui um token válido.

### Validação no servidor

A [SecurityConfig](src/main/java/br/com/software/api_tarefas/config/SecurityConfig.java) define:

| Regra | Implementação |
| --- | --- |
| Sessão HTTP do servidor | `SessionCreationPolicy.STATELESS`. |
| CSRF | Desabilitado na configuração atual. |
| CORS | Integrado ao filtro de segurança. |
| Documentação | Acesso liberado para as rotas Swagger/OpenAPI. |
| Demais requisições | Exigem autenticação. |
| Decoder JWT | Implementação customizada baseada em JJWT. |

O decoder executa `parseClaimsJws` com a chave configurada, valida a assinatura e a expiração, confere o algoritmo `HS256` e exige a presença de `sub`, `iat` e `exp`. Em seguida, converte os dados para um objeto `Jwt` utilizado pelo Spring Security.

A propriedade `jwt.secret` precisa corresponder à utilizada pela API de autenticação. A chave não é reproduzida neste documento.

A API de tarefas não emite nem renova tokens. A configuração atual da API de autenticação emite tokens com duração de uma hora; a API de tarefas respeita a expiração contida no token recebido.

Não há condições de acesso por perfil nos endpoints. A regra HTTP exige um usuário autenticado, sem utilizar o claim `role` para distinguir permissões.

## Endpoints e exemplos

Base local:

```text
http://localhost:8083/api/v1/tarefas
```

| Método | Caminho | Entrada | Sucesso |
| --- | --- | --- | --- |
| `POST` | `/api/v1/tarefas` | JSON `TarefaRequest`. | `201 Created`, com `TarefaResponse`. |
| `GET` | `/api/v1/tarefas` | Período e parâmetros de paginação. | `200 OK`, com `Page<TarefaResponse>`. |
| `PUT` | `/api/v1/tarefas/{id}` | UUID na URL e JSON `TarefaRequest`. | `200 OK`, com tarefa atualizada. |
| `PATCH` | `/api/v1/tarefas/{id}` | UUID na URL e booleano JSON. | `200 OK`, com tarefa atualizada. |
| `DELETE` | `/api/v1/tarefas/{id}` | UUID na URL. | `200 OK`, com os dados da tarefa removida. |

Todas essas operações exigem Bearer token. Os UUIDs dos exemplos são ilustrativos; utilize um UUID retornado pela sua execução.

### Cadastrar tarefa

Corpo do pedido:

```json
{
  "nome": "Revisar projeto Java",
  "data": "2026-12-20",
  "hora": "19:30",
  "categoria": "ESTUDO",
  "prioridade": "ALTA",
  "usuario": "ana@example.com"
}
```

Exemplo em Bash:

```bash
curl -i -X POST http://localhost:8083/api/v1/tarefas \
  -H 'Authorization: Bearer SEU_TOKEN_JWT' \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Revisar projeto Java","data":"2026-12-20","hora":"19:30","categoria":"ESTUDO","prioridade":"ALTA","usuario":"ana@example.com"}'
```

Exemplo de resposta `201 Created`:

```json
{
  "id": "0e10a567-8a26-4fd2-922a-f791a9e0c445",
  "nome": "Revisar projeto Java",
  "data": "2026-12-20",
  "hora": "19:30:00",
  "prioridade": "ALTA",
  "categoria": "ESTUDO",
  "usuario": "ana@example.com",
  "finalizado": false
}
```

As respostas de cadastro, edição, alteração de situação e exclusão usam os oito campos de `TarefaResponse`.

### Consultar tarefas

```bash
curl -i 'http://localhost:8083/api/v1/tarefas?dataInicio=2026-12-01&dataFim=2026-12-31&pagina=0&tamanho=10' \
  -H 'Authorization: Bearer SEU_TOKEN_JWT'
```

A consulta devolve um objeto paginado, detalhado na próxima seção. Não retorna diretamente um array na raiz.

### Editar tarefa

O `PUT` recebe os mesmos seis campos utilizados no cadastro. O UUID identifica o registro pela URL:

```bash
curl -i -X PUT http://localhost:8083/api/v1/tarefas/0e10a567-8a26-4fd2-922a-f791a9e0c445 \
  -H 'Authorization: Bearer SEU_TOKEN_JWT' \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Revisar testes da API","data":"2026-12-21","hora":"20:00","categoria":"ESTUDO","prioridade":"MEDIA","usuario":"ana@example.com"}'
```

A resposta `200 OK` contém os dados atualizados. O estado de conclusão anterior é preservado. O pedido não representa uma atualização parcial: os campos do DTO são atribuídos à entidade pelo serviço.

### Finalizar ou reabrir tarefa

Para finalizar:

```bash
curl -i -X PATCH http://localhost:8083/api/v1/tarefas/0e10a567-8a26-4fd2-922a-f791a9e0c445 \
  -H 'Authorization: Bearer SEU_TOKEN_JWT' \
  -H 'Content-Type: application/json' \
  -d 'true'
```

O corpo é um booleano JSON:

```json
true
```

Para reabrir, envie:

```json
false
```

O controller recebe `Boolean`; ele não recebe um objeto `{ "finalizado": true }`. A resposta `200 OK` é um `TarefaResponse` com a nova situação.

### Excluir tarefa

```bash
curl -i -X DELETE http://localhost:8083/api/v1/tarefas/0e10a567-8a26-4fd2-922a-f791a9e0c445 \
  -H 'Authorization: Bearer SEU_TOKEN_JWT'
```

O serviço localiza o registro, o remove e devolve seus dados. O status de sucesso é `200 OK` com JSON, sem utilização de `204 No Content`.

### Exemplo pelo PowerShell

Com o token de login disponível:

```powershell
$tokenJwt = "COLE_O_ACCESS_TOKEN_REAL"
$cabecalhos = @{ Authorization = "Bearer $tokenJwt" }

Invoke-RestMethod -Method Get -Uri "http://localhost:8083/api/v1/tarefas?dataInicio=2026-12-01&dataFim=2026-12-31&pagina=0&tamanho=10" -Headers $cabecalhos
```

O campo `content` da resposta contém as tarefas da página.

## Consulta por período e paginação

### Parâmetros

| Parâmetro | Obrigatório | Padrão | Regra |
| --- | --- | --- | --- |
| `dataInicio` | Sim | Sem padrão. | Data em `AAAA-MM-DD`. |
| `dataFim` | Sim | Sem padrão. | Deve ser igual ou posterior a `dataInicio`. |
| `pagina` | Não | `0` | Índice iniciado em zero e não negativo. |
| `tamanho` | Não | `10` | Maior que zero e no máximo `25`. |

O serviço verifica o limite máximo e a ordem das datas. A construção de `PageRequest` exige página não negativa e tamanho positivo.

Os nomes utilizados pelo serviço são `pagina` e `tamanho`. O argumento `Pageable` recebido pelo controller não é repassado ao serviço; a paginação é construída explicitamente a partir desses dois parâmetros.

### Filtro e ordenação

A consulta do repositório é escrita em JPQL, usando os atributos da entidade:

```sql
SELECT t FROM Tarefa t
WHERE t.data BETWEEN :dtMin AND :dtMax
ORDER BY t.data ASC, t.hora ASC
```

Embora utilize uma sintaxe semelhante a SQL, essa consulta referencia `Tarefa` e seus atributos; o provedor JPA a traduz para SQL.

As duas datas-limite são incluídas. A ordenação é crescente por data e depois por hora, sem critério adicional de desempate para tarefas com os dois valores iguais.

A consulta não filtra por usuário, prioridade, categoria ou situação. Tarefas finalizadas continuam sendo retornadas quando pertencem ao período.

### Formato da resposta

Trecho ilustrativo de `200 OK`, com os campos relevantes ao front-end:

```json
{
  "content": [
    {
      "id": "0e10a567-8a26-4fd2-922a-f791a9e0c445",
      "nome": "Revisar projeto Java",
      "data": "2026-12-20",
      "hora": "19:30:00",
      "prioridade": "ALTA",
      "categoria": "ESTUDO",
      "usuario": "ana@example.com",
      "finalizado": false
    }
  ],
  "number": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

A serialização de `Page` pode incluir outros metadados.

| Campo | Significado |
| --- | --- |
| `content` | Tarefas presentes na página retornada. |
| `number` | Índice da página, iniciado em zero. |
| `size` | Tamanho da página. |
| `totalElements` | Quantidade total de tarefas que atendem ao período. |
| `totalPages` | Quantidade de páginas calculada para o tamanho solicitado. |
| `first` e `last` | Indicação de primeira e última página. |

Quando não há resultados, `content` é um array vazio. O corpo continua sendo um objeto paginado.

## Respostas e tratamento de erros

Os métodos do controller envolvem a chamada ao serviço em `try/catch`. Exceções capturadas são devolvidas com `500 Internal Server Error` e o texto de `e.getMessage()`.

| Situação | Comportamento atual |
| --- | --- |
| Token ausente, inválido ou expirado | Rejeição pelo Spring Security com status `401`, sem formato JSON próprio definido no projeto. |
| Tamanho acima de 25 | `500` e mensagem do serviço. |
| Data inicial posterior à final | `500` e mensagem do serviço. |
| Página negativa ou tamanho não positivo | Falha ao construir `PageRequest`, capturada como `500`. |
| UUID válido, mas tarefa inexistente em alteração, situação ou exclusão | `500` e mensagem específica da operação. |
| Categoria/prioridade fora do enum | Exceção na conversão com `valueOf`, capturada como `500`. |
| Falha de persistência ou conexão dentro da chamada ao serviço | `500` e texto da exceção capturada. |
| Formato inválido de UUID/data, parâmetro obrigatório ausente ou JSON incompatível | Rejeição pelo framework antes da execução do método, como `400 Bad Request`. |

Mensagens literais das regras do serviço:

| Situação | Mensagem |
| --- | --- |
| Limite de paginação | `A quantidade máxima de registros por página é de 25.` |
| Período invertido | `Período de datas inválio.` |
| Edição de tarefa inexistente | `Tarefa não encontrada para edição.` |
| Situação de tarefa inexistente | `Tarefa não encontrada para finalizar.` |
| Exclusão de tarefa inexistente | `Tarefa não encontrada para exclusão.` |

O status de tarefa inexistente nessas operações é `500`, conforme o código atual. O controller não converte essas exceções em `404`.

Não existe um handler global de erros no repositório nem um envelope JSON único com `mensagem`. O cliente pode receber JSON em sucessos, texto em falhas capturadas e respostas de erro geradas pelo framework em outras situações.

## Banco de dados PostgreSQL

### Conexão padrão

| Propriedade | Valor |
| --- | --- |
| Banco | `bd-tarefas` |
| SGBD no Compose | PostgreSQL 16. |
| Usuário local | `software` |
| Senha local de desenvolvimento | `software` |
| Host na máquina | `localhost` |
| Porta publicada | `5435` |
| Host na rede Docker | `postgres` |
| Porta interna | `5432` |
| Driver | `org.postgresql.Driver` |

URL JDBC para a aplicação executada na máquina:

```text
jdbc:postgresql://localhost:5435/bd-tarefas
```

O Compose cria o banco ao inicializar um volume vazio. O Hibernate utiliza `ddl-auto: update` para criar ou atualizar o esquema conforme a entidade. Não é necessário executar manualmente um `schema.sql` no fluxo padrão.

### Tabela tarefas

A entidade [Tarefa.java](src/main/java/br/com/software/api_tarefas/entities/Tarefa.java) declara `@Table(name = "tarefas")`.

| Coluna | Mapeamento |
| --- | --- |
| `id` | Chave primária UUID; geração `GenerationType.UUID`. |
| `nome` | String de até 150 caracteres; `nullable = false`. |
| `data` | `LocalDate`; `nullable = false`. |
| `hora` | `LocalTime`; `nullable = false`. |
| `prioridade` | `EnumType.STRING`, até 20 caracteres; `nullable = false`. |
| `categoria` | `EnumType.STRING`, até 10 caracteres; `nullable = false`. |
| `usuario` | String de até 50 caracteres; `nullable = false`. |
| `finalizado` | Booleano; `nullable = false`. |

A tabela apresenta os mapeamentos do código, sem reproduzir um DDL extraído de uma instância do banco. Os enums são persistidos pelos nomes, como `ESTUDO` e `ALTA`.

O modelo não possui colunas de data de criação, data de alteração ou histórico de conclusão. A situação disponível é o booleano atual `finalizado`.

### Relação com a autenticação

O usuário autenticado é mantido no MySQL da `api-autenticacao`. O PostgreSQL de tarefas armazena apenas o texto `usuario` recebido na requisição; não há entidade `Usuario` nem associação JPA com o banco de contas neste repositório.

O token permite autenticar o acesso HTTP. A persistência de uma tarefa não consulta o MySQL para confirmar o e-mail enviado no corpo.

## Configuração da aplicação

O arquivo [application.yaml](src/main/resources/application.yaml) contém:

| Propriedade | Configuração atual | Finalidade |
| --- | --- | --- |
| `server.port` | `8083` | Porta HTTP. |
| `spring.application.name` | `api-tarefas` | Nome da aplicação. |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5435/bd-tarefas` | Conexão da execução na máquina. |
| `spring.datasource.username` | `software` | Usuário do banco. |
| `spring.datasource.password` | `software` | Senha local configurada. |
| `spring.datasource.driver-class-name` | `org.postgresql.Driver` | Driver JDBC. |
| `spring.jpa.hibernate.ddl-auto` | `update` | Atualização do esquema. |
| `spring.jpa.show-sql` | `true` | Exibição das instruções SQL. |
| `spring.jpa.properties.hibernate.format_sql` | `true` | Formatação das instruções nos logs. |
| `jwt.secret` | Chave definida no serviço | Validação da assinatura JWT. |
| `cors.enable` | `http://localhost:4200/` | Configuração da origem do front-end local. |

No Compose, `SPRING_DATASOURCE_URL` aponta para `jdbc:postgresql://postgres:5432/bd-tarefas`. As demais propriedades continuam sendo obtidas da configuração da aplicação, salvo outras substituições do ambiente de execução.

A API não possui uma propriedade local de emissão/renovação de token. A validade recebida é conferida a partir de `exp`.

### CORS

A classe [CorsConfig](src/main/java/br/com/software/api_tarefas/config/CorsConfig.java) aplica as regras a `/**`:

| Item | Configuração |
| --- | --- |
| Origem permitida | Valor de `cors.enable`. |
| Métodos | `POST`, `PUT`, `PATCH`, `DELETE` e `GET`. |
| Cabeçalhos | `*`. |

O Spring Security habilita CORS em sua cadeia de filtros. A configuração local aponta para a interface Angular na porta `4200`.

Protocolo, host e porta compõem a origem considerada pelo navegador. O endereço usado para abrir a interface deve corresponder à origem permitida.

## Infraestrutura Docker

O [docker-compose.yml](docker-compose.yml) define o projeto `api-tarefas` com três serviços:

| Serviço | Imagem/build | Porta da máquina → contêiner | Função |
| --- | --- | --- | --- |
| `postgres` | `postgres:16` | `5435 → 5432` | Armazenar as tarefas. |
| `api` | Build do Dockerfile local | `8083 → 8083` | Executar a aplicação Java. |
| `pgadmin` | `dpage/pgadmin4:9` | `5054 → 80` | Administrar o PostgreSQL. |

Os serviços compartilham a rede lógica `tarefas_network`, com driver `bridge`, e utilizam `restart: unless-stopped`.

### Volumes e inicialização

| Recurso | Configuração |
| --- | --- |
| Volume lógico `postgres_data` | Montado em `/var/lib/postgresql/data`. |
| Volume lógico `pgadmin_data` | Montado em `/var/lib/pgadmin`. |
| Dependência da API | Aguarda `postgres` em estado saudável. |
| Dependência do pgAdmin | Aguarda `postgres` em estado saudável. |

O PostgreSQL possui health check com `pg_isready`, intervalo de 10 segundos, timeout de 5 segundos, 5 tentativas e período inicial de 30 segundos.

O pgAdmin verifica `/misc/ping` por HTTP, com intervalo de 30 segundos, timeout de 10 segundos, 5 tentativas e período inicial de 60 segundos.

O serviço `api` não possui health check próprio no Compose. Após a disponibilidade do banco, a aplicação ainda executa a inicialização Spring/JPA e a atualização do esquema.

### Imagem da aplicação

O Dockerfile utiliza dois estágios:

1. Compilação com Maven e Java 21 por meio de `mvn -B clean package -DskipTests`.
2. Execução do JAR em Java 21 JRE, com o usuário de sistema `appuser`, UID `10001`.

O artefato `target/api-tarefas-0.0.1-SNAPSHOT.jar` é copiado para `/app/app.jar`.

O build da imagem não executa os testes devido a `-DskipTests`.

## Como executar

### Pré-requisitos

| Execução | Requisitos |
| --- | --- |
| Todos os serviços em Docker | Git, Docker em execução e Docker Compose. |
| Java na máquina e banco em Docker | Git, JDK 21, Docker e Docker Compose. |
| Operações protegidas | Um JWT válido, obtido na API de autenticação. |

A primeira execução depende de acesso à internet para baixar imagens e dependências.

### Opção 1: aplicação e banco em Docker

```bash
git clone https://github.com/Safforcks/api-tarefas.git
cd api-tarefas
docker compose up -d --build
```

Verifique os serviços e os logs:

```bash
docker compose ps
docker compose logs --tail=80 api
docker compose logs --tail=80 postgres
```

Depois da inicialização:

| Recurso | Endereço |
| --- | --- |
| API de tarefas | `http://localhost:8083/api/v1/tarefas` |
| Swagger UI | [http://localhost:8083/swagger-ui/index.html](http://localhost:8083/swagger-ui/index.html) |
| OpenAPI JSON | [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs) |
| pgAdmin | [http://localhost:5054](http://localhost:5054) |

A inicialização da aplicação não depende de uma chamada à API de autenticação. Para usar os endpoints de tarefas, o cliente precisa apresentar um token aceito.

### Opção 2: aplicação Java na máquina

Na raiz do projeto, inicie somente a infraestrutura:

```bash
docker compose up -d postgres pgadmin
```

Aguarde o PostgreSQL estar saudável e execute:

Linux/macOS:

```bash
java -version
chmod +x mvnw
./mvnw spring-boot:run
```

Windows/PowerShell:

```powershell
java -version
.\mvnw.cmd spring-boot:run
```

A configuração padrão acessa `localhost:5435`. Se o contêiner `api` já estiver executando, pare-o com `docker compose stop api` antes de iniciar outro processo na porta `8083`.

### Build e execução do JAR

Para empacotar com execução dos testes, mantenha o PostgreSQL configurado disponível.

Linux/macOS:

```bash
./mvnw clean package
java -jar target/api-tarefas-0.0.1-SNAPSHOT.jar
```

Windows/PowerShell:

```powershell
.\mvnw.cmd clean package
java -jar target/api-tarefas-0.0.1-SNAPSHOT.jar
```

O JAR também utiliza a configuração de conexão da aplicação.

### Acesso pelo pgAdmin

1. Abra [http://localhost:5054](http://localhost:5054).
2. Entre com `admin@software.com` e senha `software`.
3. Registre um servidor com nome de exibição livre.
4. Use a configuração abaixo.

| Campo | Valor |
| --- | --- |
| Host name/address | `postgres` |
| Port | `5432` |
| Maintenance database | `bd-tarefas` |
| Username | `software` |
| Password | `software` |

O pgAdmin executa dentro da rede Docker, por isso utiliza o nome do serviço e a porta interna. Ferramentas executadas diretamente na máquina utilizam `localhost:5435`.

### Encerrar o ambiente

Para o processo Java no terminal, use `Ctrl+C`. Para os contêineres:

```bash
docker compose down
```

Os volumes nomeados são preservados. A opção `down -v` remove os volumes e apaga os dados persistidos de PostgreSQL e pgAdmin desse ambiente.

## Integração com o Web Agenda

O Angular utiliza a base `http://localhost:8083/api/v1/tarefas`. Os componentes leem a sessão salva no login e acrescentam o cabeçalho Bearer às requisições.

| Componente | Uso da API |
| --- | --- |
| [CadastrarTarefa](https://github.com/Safforcks/web-agenda/blob/main/src/app/components/pages/cadastrar-tarefa/cadastrar-tarefa.ts) | Envia os seis campos do pedido e preenche `usuario` com o e-mail da sessão. |
| [ConsultarTarefas](https://github.com/Safforcks/web-agenda/blob/main/src/app/components/pages/consultar-tarefas/consultar-tarefas.ts) | Consulta páginas, envia o booleano de situação e exclui registros após confirmação. |
| [EditarTarefa](https://github.com/Safforcks/web-agenda/blob/main/src/app/components/pages/editar-tarefa/editar-tarefa.ts) | Atualiza a tarefa por UUID e envia o e-mail da sessão no corpo. |
| [Dashboard](https://github.com/Safforcks/web-agenda/blob/main/src/app/components/pages/dashboard/dashboard.ts) | Percorre as páginas do período para calcular os indicadores no navegador. |

### Consulta e edição na interface

A consulta usa páginas de 10 registros, com filtros de data inicial e final. Após alterar o status ou excluir, recarrega os resultados. Se a exclusão remover o último item de uma página posterior à primeira, solicita a página anterior.

Ao selecionar **Editar**, o front-end navega para `/editar-tarefas` levando o objeto pelo estado de navegação. A API não é consultada por uma rota GET individual nesse fluxo.

As respostas de `PUT`, `PATCH` e `DELETE` contêm o objeto `TarefaResponse`, mesmo quando o cliente utiliza uma tipagem `void` e não utiliza o corpo recebido.

### Dados do dashboard

O dashboard seleciona inicialmente o mês atual, calculado pelo navegador, e consulta páginas de 25 registros. Ele percorre todas as páginas e calcula:

- Total de tarefas do período.
- Quantidade de finalizadas e pendentes.
- Distribuição por prioridade.
- Distribuição por categoria.
- Percentuais utilizados nas barras da interface.

Esses cálculos utilizam as tarefas devolvidas pela consulta compartilhada. Não existe um endpoint separado de resumo.

### Executar os três projetos

Com os repositórios em pastas irmãs, a partir da pasta `api-tarefas`:

```bash
docker compose up -d --build
docker compose -f ../api-autenticacao/docker-compose.yml up -d --build
```

Em outro terminal, dentro de `web-agenda`:

```bash
npm ci
npm start
```

| Componente | Endereço |
| --- | --- |
| Interface | `http://localhost:4200` |
| Autenticação | `http://localhost:8082` |
| Tarefas | `http://localhost:8083` |

Os requisitos de Node.js e a execução detalhada estão no [README do web-agenda](https://github.com/Safforcks/web-agenda#readme). Cadastro, login e emissão de JWT estão no [README da api-autenticacao](https://github.com/Safforcks/api-autenticacao#readme).

## Testes e verificação manual

### Teste existente

O arquivo [ApiTarefasApplicationTests.java](src/test/java/br/com/software/api_tarefas/ApiTarefasApplicationTests.java) contém um teste `contextLoads()` com `@SpringBootTest`.

Ele carrega o contexto e a infraestrutura configurada. Não exercita o CRUD por HTTP, as regras de paginação ou a validação de tokens.

O repositório não possui perfil de teste com H2. Na execução padrão, a inicialização JPA do teste utiliza o PostgreSQL definido na configuração.

Para executar em Linux/macOS:

```bash
docker compose up -d --wait postgres
./mvnw test
```

A opção `--wait` aguarda o banco ficar saudável antes de o comando encerrar. No Windows/PowerShell:

```powershell
docker compose up -d --wait postgres
.\mvnw.cmd test
```

### Roteiro manual

Com banco, API e token disponíveis:

1. Cadastre uma tarefa e guarde o UUID retornado.
2. Consulte um período que inclua sua data e confira a presença do registro.
3. Com mais de 10 registros no período, altere `pagina` e confira os metadados.
4. Atualize os seis campos por `PUT` e consulte novamente.
5. Envie `true` por `PATCH` e confira `finalizado`.
6. Envie `false` e confira o retorno à situação pendente.
7. Exclua o registro e confirme que ele saiu da consulta e do banco.
8. Repita uma operação por esse UUID removido e confira o retorno de erro descrito no contrato.
9. Consulte com datas invertidas ou tamanho acima de 25 e confira as mensagens das regras.
10. Teste uma chamada sem token ou com token inválido e confira a rejeição de autenticação.

O sucesso desse roteiro exige comunicação real com o PostgreSQL e requisições autenticadas. A criação da imagem Docker pula a execução dos testes.

## Swagger e OpenAPI

A documentação é liberada na configuração de segurança pelos caminhos:

- `/swagger-ui.html`
- `/swagger-ui/**`
- `/v3/api-docs/**`

A classe [SwaggerConfig.java](src/main/java/br/com/software/api_tarefas/config/SwaggerConfig.java) define o título `API de Tarefas`, versão documental `1.0.0` e contato `Rainer Sacks - COTI Informática`.

| Recurso | Endereço |
| --- | --- |
| Interface | [http://localhost:8083/swagger-ui/index.html](http://localhost:8083/swagger-ui/index.html) |
| Especificação | [http://localhost:8083/v3/api-docs](http://localhost:8083/v3/api-docs) |

O `SwaggerConfig` atual configura metadados sem declarar explicitamente um esquema Bearer. A liberação da documentação não libera os endpoints de tarefas. Os exemplos deste README e o front-end enviam o token pelo cabeçalho HTTP.

A versão documental `1.0.0` é distinta da versão Maven do artefato, `0.0.1-SNAPSHOT`.

## Consultas administrativas e diagnóstico

### Acessar o PostgreSQL

```bash
docker compose exec postgres psql -U software -d bd-tarefas
```

Para conferir a estrutura da tabela diretamente pelo cliente:

```bash
docker compose exec postgres psql -U software -d bd-tarefas -c "\d tarefas"
```

Consulta administrativa das tarefas:

```sql
SELECT id, nome, data, hora, categoria, prioridade, usuario, finalizado
FROM tarefas
ORDER BY data ASC, hora ASC;
```

A consulta administrativa não passa pela autenticação HTTP da API; ela utiliza a conexão de banco fornecida ao cliente PostgreSQL.

### Situações comuns

| Situação | Verificação |
| --- | --- |
| Requisição retorna `401` | Confira o cabeçalho Bearer, o token copiado, a expiração e a correspondência de `jwt.secret`. |
| Login funciona, mas tarefas falham | Confira a aplicação na porta `8083` e os logs de segurança/conexão. |
| Navegador apresenta erro de CORS | Confira a origem de acesso ao Angular e `cors.enable`. |
| `PATCH` rejeita o corpo | Envie `true` ou `false` como booleano JSON, com `Content-Type: application/json`. |
| Consulta sem datas é rejeitada | Informe os dois parâmetros obrigatórios. |
| Período invertido ou tamanho acima de 25 retorna `500` | Esse é o tratamento aplicado pelo controller às exceções do serviço. |
| Consulta pede outra página, mas continua no padrão | Use `pagina` e `tamanho`, os parâmetros utilizados pelo serviço. |
| API na máquina não conecta ao PostgreSQL | Confira `localhost:5435`, o banco e as credenciais. |
| API em contêiner não conecta | Confira a URL com `postgres:5432` injetada pelo Compose. |
| pgAdmin não conecta usando `localhost:5435` | Dentro do pgAdmin em contêiner, utilize `postgres:5432`. |
| Porta ocupada ao iniciar | Confira processos ou contêineres nas portas `8083`, `5435` e `5054`. |
| Nome de categoria/prioridade gera erro | Use os nomes exatos dos enums, em maiúsculas e sem acentos. |
| Texto maior que o limite falha ao salvar | Confira os limites declarados na entidade. |
| Tarefa de outro usuário aparece | A consulta atual não filtra pelo usuário autenticado. |
| Teste de contexto falha sem banco | A suíte usa a configuração PostgreSQL e não tem um perfil em memória. |
| Raiz da aplicação não abre o Swagger | Utilize `/swagger-ui/index.html`; a raiz não é uma página inicial do projeto. |

## Telas da integração

As seis capturas já presentes no repositório foram preservadas abaixo.

### Dashboard

<img width="1920" height="1020" alt="image" src="https://github.com/user-attachments/assets/d0dea87b-3524-47ab-a110-7c73bcbdecef" />

<img width="1920" height="1020" alt="image" src="https://github.com/user-attachments/assets/89162fce-3096-412b-9e62-078d76f07c3b" />

### Cadastro de tarefa

<img width="1920" height="1020" alt="Captura de tela 2026-12-17 235756" src="https://github.com/user-attachments/assets/c13a8c8f-4777-410b-a674-2e06a021594f" />

### Consulta e gerenciamento de tarefas

<img width="1920" height="1020" alt="Captura de tela 2026-12-17 235801" src="https://github.com/user-attachments/assets/bc2c8354-9ed7-4c06-942f-405f662fb1d6" />

<img width="1920" height="1020" alt="Captura de tela 2026-12-17 235859" src="https://github.com/user-attachments/assets/c3ce2974-5f5e-4c71-9221-ad667b7e0e09" />

<img width="1920" height="1020" alt="Captura de tela 2026-12-17 235906" src="https://github.com/user-attachments/assets/6553eac5-9256-4c01-90eb-062c8ecf2bb3" />


## Fontes e referências

### Código-fonte utilizado

| Assunto | Fonte |
| --- | --- |
| Rotas, status e erros capturados | [TarefaController.java](src/main/java/br/com/software/api_tarefas/controllers/TarefaController.java). |
| Regras das operações e paginação | [TarefaService.java](src/main/java/br/com/software/api_tarefas/services/TarefaService.java). |
| Consulta JPQL e ordenação | [TarefaRepository.java](src/main/java/br/com/software/api_tarefas/repositories/TarefaRepository.java). |
| Modelo persistido | [Tarefa.java](src/main/java/br/com/software/api_tarefas/entities/Tarefa.java). |
| Pedidos e respostas | [TarefaRequest.java](src/main/java/br/com/software/api_tarefas/dtos/TarefaRequest.java) e [TarefaResponse.java](src/main/java/br/com/software/api_tarefas/dtos/TarefaResponse.java). |
| Classificações | [Categoria.java](src/main/java/br/com/software/api_tarefas/enums/Categoria.java) e [Prioridade.java](src/main/java/br/com/software/api_tarefas/enums/Prioridade.java). |
| Validação JWT e CORS | [SecurityConfig.java](src/main/java/br/com/software/api_tarefas/config/SecurityConfig.java) e [CorsConfig.java](src/main/java/br/com/software/api_tarefas/config/CorsConfig.java). |
| Execução e dependências | [application.yaml](src/main/resources/application.yaml), [pom.xml](pom.xml), [Dockerfile](Dockerfile) e [docker-compose.yml](docker-compose.yml). |
| Teste existente | [ApiTarefasApplicationTests.java](src/test/java/br/com/software/api_tarefas/ApiTarefasApplicationTests.java). |
| Emissão de tokens no outro serviço | [UsuarioService.java](https://github.com/Safforcks/api-autenticacao/blob/main/src/main/java/br/com/software/api_autenticacao/services/UsuarioService.java). |

### Documentação oficial de apoio

- [Spring Data — PageRequest e regras dos parâmetros](https://docs.spring.io/spring-data/commons/docs/current/api/org/springframework/data/domain/PageRequest.html).
- [Spring Data JPA — métodos de consulta](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html).
- [Spring Security — resource server JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html).
- [Spring Boot — inicialização do banco e Hibernate](https://docs.spring.io/spring-boot/how-to/data-initialization.html).
- [PostgreSQL 16 — tipos de dados](https://www.postgresql.org/docs/16/datatype.html).
- [PostgreSQL — imagem oficial e inicialização](https://hub.docker.com/_/postgres).
- [Docker Compose — dependências e health checks](https://docs.docker.com/compose/how-tos/startup-order/).
- [Docker Compose — comando up e opção --wait](https://docs.docker.com/reference/cli/docker/compose/up/).
- [springdoc-openapi — documentação da biblioteca](https://springdoc.org/).

