# Tasks API

API REST reativa para cadastro e acompanhamento de tarefas. O projeto usa Java 17 e Spring Boot, persiste dados no MongoDB, consulta endereços pelo CEP via ViaCEP e publica notificações de tarefas no Kafka.

## Tecnologias

- Java 17 e Gradle
- Spring Boot 3.5
- Spring WebFlux e Project Reactor
- MongoDB Reactive
- Apache Kafka
- Springdoc OpenAPI / Swagger UI

## Pré-requisitos

- JDK 17
- Docker com Docker Compose (para iniciar o Kafka)
- MongoDB disponível em `localhost:27017`
- Acesso à internet para consultas ao ViaCEP

O arquivo `src/docker-compose.yml` define o broker Kafka, expondo `localhost:9092`. O MongoDB não está incluído no Compose deste projeto.

## Como executar

Na raiz do projeto, inicie o Kafka:

```bash
docker compose -f src/docker-compose.yml up -d
```

Inicie o MongoDB separadamente e execute a aplicação:

```bash
./gradlew bootRun
```

No Windows, use `gradlew.bat bootRun`. Por padrão, a aplicação fica disponível em `http://localhost:8080`. Para encerrar o Kafka, execute `docker compose -f src/docker-compose.yml down`; os dados persistem no volume `kafka_data`.

## API

Todas as rotas usam o prefixo `/task`. Os exemplos usam `http://localhost:8080` como base.

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/task/tasks` | Lista tarefas com filtros e paginação. |
| `POST` | `/task/insert` | Cadastra uma tarefa; o estado inicial é `INSERT` e a data é preenchida automaticamente. |
| `PUT` | `/task/update` | Atualiza título, descrição e prioridade de uma tarefa. |
| `DELETE` | `/task/{id}` | Exclui uma tarefa. Retorna `204 No Content`. |
| `POST` | `/task/start-task?id={id}&zipcode={cep}` | Inicia uma tarefa e associa o endereço consultado pelo CEP. |
| `POST` | `/task/done` | Marca várias tarefas como concluídas. |
| `POST` | `/task/refresh/createdAt` | Preenche a data de criação das tarefas que ainda não têm data. |

### Listar e filtrar tarefas

Parâmetros opcionais: `id`, `title`, `description`, `priority`, `state`, `pageNumber` e `pageSize`. `pageNumber` começa em zero, o padrão de `pageSize` é 10 e a ordenação é por título crescente. Os estados aceitos são `INSERT`, `DOING` e `DONE`.

```http
GET /task/tasks?state=DOING&pageNumber=0&pageSize=10
```

A resposta contém uma página (`Page<TaskDTO>`) com conteúdo e metadados de paginação.

### Criar tarefa

```http
POST /task/insert
Content-Type: application/json

{
  "title": "Preparar apresentação",
  "description": "Organizar os tópicos da apresentação",
  "priority": 2
}
```

### Atualizar tarefa

```http
PUT /task/update
Content-Type: application/json

{
  "id": "ID_DA_TAREFA",
  "title": "Revisar apresentação",
  "description": "Revisar os tópicos e os slides da apresentação",
  "priority": 1
}
```

### Iniciar tarefa com endereço

```http
POST /task/start-task?id=ID_DA_TAREFA&zipcode=01001000
```

O CEP é consultado no ViaCEP, o endereço é salvo na tarefa, o estado passa a `DOING` e uma notificação é enviada ao tópico Kafka `task-notification-v1`.

### Concluir tarefas

Envie uma lista de IDs no corpo. IDs inexistentes são ignorados na lista retornada.

```http
POST /task/done
Content-Type: application/json

["ID_1", "ID_2"]
```

### Formato de resposta

Os endpoints de tarefa retornam objetos com esta estrutura (o campo `address` pode ser `null`):

```json
{
  "id": "ID_DA_TAREFA",
  "title": "Preparar apresentação",
  "description": "Organizar os tópicos da apresentação",
  "priority": 2,
  "state": "INSERT",
  "address": null,
  "createdAt": "2026-12-09"
}
```

## Documentação interativa

Com a aplicação em execução, a interface Swagger UI fica normalmente em `http://localhost:8080/swagger-ui.html`; o documento OpenAPI JSON fica em `http://localhost:8080/v3/api-docs`.

## Comportamentos automáticos

- A cada 10 segundos, o serviço procura tarefas no estado `DOING` com data de criação há mais de 7 dias e as marca como `DONE`.
- O consumidor Kafka escuta o tópico `task-notification-v1` e marca como concluída a tarefa recebida.
- A rota `/task/refresh/createdAt` corrige registros antigos que não tenham data de criação.

## Configuração

As configurações padrão estão em `src/main/resources/application.properties`: banco `tasks` no MongoDB local, ViaCEP em `https://viacep.com.br/ws` e Kafka em `localhost:9092`. Ajuste essas propriedades para outros ambientes; evite incluir credenciais reais no repositório.

## Estrutura do código

- `data/web`: controlador HTTP.
- `service`: regras de negócio de tarefas e endereços.
- `data/repository`: acesso reativo ao MongoDB e consultas paginadas.
- `data/client`: cliente HTTP para o ViaCEP.
- `message`: produtor e consumidor Kafka.
- `core`: entidades, estados, DTOs, conversores e exceções.
- `util/config`: configuração do cliente HTTP e OpenAPI.

## Observações

Os DTOs de entrada declaram restrições de validação, mas os parâmetros dos controladores não usam `@Valid`; essas restrições podem não ser aplicadas às chamadas HTTP. Na busca paginada, `priority` tem padrão `0` e a consulta considera valores não nulos, então a listagem sem esse parâmetro também filtra por prioridade zero.
