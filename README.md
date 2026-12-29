# 💊 Vitta — Gerenciamento de Medicamentos

Aplicativo mobile para ajudar **pessoas idosas** a seguir seus tratamentos: o que tomar, quanto e em que horário, com lembretes no celular e histórico das doses tomadas.

> [!IMPORTANT]
> **Refatoração em andamento** na branch `refactor`.
> - **Backend:** API já reescrita em inglês, com rotas REST e organizada por funcionalidade. O banco é criado por migrations do Flyway.
> - **App:** ainda usa as rotas antigas (`/api/medicamentoApi`, `/api/tratamentoApi`...) e por isso **não conversa com o backend atual** até ser adaptado, na próxima fase.

## 📌 Sobre o projeto

Quem toma vários remédios por dia, com horários e durações diferentes, esquece doses, toma em dobro e chega à consulta sem saber dizer o que tomou. O Vitta organiza essa rotina: a pessoa cadastra o tratamento uma vez e o app cuida do resto.

O público-alvo guia as decisões de produto:

- **Interface simples**, com fontes grandes, alto contraste e poucos passos por tarefa.
- **Lembretes confiáveis**, a funcionalidade mais importante do app.
- **Mensagens claras**, em português e sem termos técnicos, inclusive nos erros da API.

## ✨ Diferenciais

- **Agenda gerada automaticamente:** ao cadastrar um tratamento (medicamento, dose, frequência, início e fim), todas as doses são criadas sozinhas, sem precisar montar horário por horário.
- **Uma ação para registrar a dose:** marcar a dose como tomada já grava o histórico de adesão. Doses não tomadas a tempo aparecem como esquecidas.
- **Relatório para levar à consulta:** PDF gerado pela API com a adesão de cada tratamento (doses tomadas, com atraso e esquecidas), os medicamentos em uso e as doses dia a dia.
- **Dados protegidos:** autenticação JWT, cada usuário só acessa os próprios dados, segredos fora do código e fotos guardadas como imagens privadas.
- **Exclusão segura:** excluir um medicamento ou tratamento não apaga o histórico. Doses, histórico e tratamentos com mais de 12 meses são removidos automaticamente.

## 🧩 Funcionalidades

| | |
| :--- | :--- |
| 👤 **Conta** | Cadastro, login e perfil |
| 🏠 **Início** | Doses do dia e calendário que destaca os dias com doses |
| 💊 **Medicamentos** | Biblioteca pessoal de medicamentos, com foto e sugestão de nomes a partir da lista da ANVISA |
| 🩺 **Tratamentos** | Liga um medicamento a um cronograma e gera as doses |
| ⏰ **Lembretes** | Notificações no horário de cada dose |
| 📜 **Histórico** | Registro das doses tomadas e relatório em PDF |

Fluxo central: `Medicamento → Tratamento → (gera) Doses → (tomar) Histórico`

## 🛠️ Tecnologias

| Camada | Stack |
| :--- | :--- |
| **Backend** (`vittaBackend/`) | Java 21, Spring Boot 3.5, Spring Security + JWT, Spring Data JPA, PostgreSQL 17, SpringDoc (Swagger), Cloudinary, OpenPDF, Maven |
| **Mobile** (`vittaFrontend/`) | React Native 0.81, Expo SDK 54, TypeScript, Expo Router, Axios, expo-notifications |
| **Infra** | Docker (PostgreSQL local e imagem da API), Jenkins, EAS Build |

## 📁 Estrutura

```
vittaBackend/src/main/java/com/vitta/vittaBackend/
├── auth/ user/ medication/ medicationcatalog/ treatment/ dose/ doselog/ report/   # uma pasta por funcionalidade:
│                                                               # entidade, repository, service e controller,
│                                                               # com enums/, support/ e dto/
├── security/ storage/ exception/ errorlog/ config/ web/        # transversais
└── shared/                                                     # utilitários usados por mais de um módulo

vittaFrontend/src/
├── app/        # rotas do Expo Router (cada arquivo vira uma tela)
├── screens/    # implementação das telas
└── components/ api/ contexts/ enums/ hooks/ services/ types/ constants/
```

## 🚀 Como executar

### Backend

Pré-requisitos: Java 21 e Docker.

```sh
cd vittaBackend
cp .env.example .env            # preencha as variáveis abaixo
docker compose up -d postgres   # PostgreSQL local
./mvnw spring-boot:run          # API em http://localhost:8407
```

| Variável | Descrição |
| :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `dev` (padrão) ou `prod` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexão com o banco. No dev, também criam o usuário do container |
| `FLYWAY_URL` | Opcional: URL só para as migrations; sem ela, vale a `DB_URL` |
| `JWT_SECRET` | Chave longa e aleatória para assinar os tokens |
| `CLOUDINARY_URL` | `cloudinary://<api_key>:<api_secret>@<cloud_name>` (Console do Cloudinary > Settings > API Keys) |

Testes: `./mvnw test`. Com `CLOUDINARY_URL` definida, também roda um teste de integração que envia e apaga uma imagem na pasta `vitta/test`.

#### Catálogo de medicamentos

As sugestões de nomes vêm de `src/main/resources/catalog/medication-catalog.csv`, gerado a partir dos [dados abertos da ANVISA](https://dados.anvisa.gov.br/dados/). Para atualizar a lista, rode na pasta `vittaBackend`, execute os testes e faça o commit do arquivo:

```sh
java scripts/GenerateMedicationCatalog.java
```

#### Banco de dados

As tabelas e os perfis de acesso (roles) são criados pelo Flyway quando a API sobe, a partir de `src/main/resources/db/migration`. Para mudar o banco, crie um novo arquivo (`V2__descricao.sql`, `V3__...`) e nunca edite um que já foi aplicado. O Hibernate só confere se as entidades batem com as tabelas.

Para rodar também a API em container: `docker compose up -d --build`.

### App

Pré-requisitos: Node.js e um emulador Android ou o app Expo Go no celular.

```sh
cd vittaFrontend
cp .env.example .env    # EXPO_PUBLIC_API_URL: http://10.0.2.2:8407 (emulador) ou http://<IP-do-PC>:8407 (celular)
npm install
npx expo start
```

## 📚 Documentação da API

Com o backend rodando no profile `dev`, a documentação interativa fica em **http://localhost:8407/swagger-ui.html**. Todas as rotas exigem token JWT, exceto cadastro (`POST /api/users`), login, renovação da sessão e logout.

| Recurso | Rotas |
| :--- | :--- |
| **Sessão** | `POST /api/auth/login`, `/refresh`, `/logout` |
| **Usuário** | `POST /api/users`; `GET`, `PATCH`, `DELETE /api/users/me`; `PATCH /me/password`; `PUT`, `DELETE /me/photo` |
| **Medicamentos** | `GET`, `POST /api/medications`; `GET`, `PATCH`, `DELETE /{id}`; `PUT`, `DELETE /{id}/photo` |
| **Catálogo de medicamentos** | `GET /api/medication-catalog?q=` (até 10 sugestões de nomes) |
| **Tratamentos** | `GET`, `POST /api/treatments`; `GET`, `PATCH`, `DELETE /{id}`; `PATCH /{id}/complete` |
| **Doses** | `GET /api/doses` (por período), `GET /api/doses/{id}`, `GET /api/treatments/{id}/doses`, `PATCH /api/doses/{id}/take`, `GET /api/doses/report` (PDF) |
| **Histórico** | `GET /api/dose-logs` (por período), `GET /api/dose-logs/{id}` |

As listagens por período aceitam até 62 dias.
