# 💊 Vitta — Gerenciamento de Medicamentos

Aplicativo mobile para ajudar **pessoas idosas** a seguir seus tratamentos: o que tomar, quanto e em que horário, com lembretes no celular e histórico das doses tomadas.

> [!IMPORTANT]
> **Refatoração em andamento.** O projeto está passando por uma reestruturação grande na branch `refactor`. Rotas, nomes e estrutura de pastas ainda vão mudar até ela ser concluída.

## 📌 Sobre o projeto

Quem toma vários remédios por dia, com horários e durações diferentes, esquece doses, toma em dobro e chega à consulta sem saber dizer o que tomou. O Vitta organiza essa rotina: a pessoa cadastra o tratamento uma vez e o app cuida do resto.

O público-alvo guia as decisões de produto:

- **Interface simples**, com fontes grandes, alto contraste e poucos passos por tarefa.
- **Lembretes confiáveis**, a funcionalidade mais importante do app.
- **Mensagens claras**, em português e sem termos técnicos, inclusive nos erros da API.

## ✨ Diferenciais

- **Agenda gerada automaticamente:** ao cadastrar um tratamento (medicamento, dose, frequência, início e fim), todas as doses são criadas sozinhas, sem precisar montar horário por horário.
- **Uma ação para registrar a dose:** marcar o lembrete como "tomado" já grava o histórico de adesão.
- **Histórico para levar à consulta**, com relatório mensal em PDF.
- **Dados protegidos:** autenticação JWT, cada usuário só acessa os próprios dados, segredos fora do código e fotos guardadas como imagens privadas.
- **Nada se perde:** exclusões são lógicas, o histórico do usuário é preservado.

## 🧩 Funcionalidades

| | |
| :--- | :--- |
| 👤 **Conta** | Cadastro, login e perfil |
| 🏠 **Início** | Doses do dia e calendário que destaca os dias com agendamentos |
| 💊 **Medicamentos** | Biblioteca pessoal de medicamentos |
| 🩺 **Tratamentos** | Liga um medicamento a um cronograma e gera os agendamentos |
| ⏰ **Lembretes** | Notificações no horário de cada dose |
| 📜 **Histórico** | Registro das doses tomadas e relatório mensal |

Fluxo central: `Medicamento → Tratamento → (gera) Agendamentos → (concluir) Histórico`

## 🛠️ Tecnologias

| Camada | Stack |
| :--- | :--- |
| **Backend** (`vittaBackend/`) | Java 21, Spring Boot 3.5, Spring Security + JWT, Spring Data JPA, PostgreSQL 17, SpringDoc (Swagger), Cloudinary, Maven |
| **Mobile** (`vittaFrontend/`) | React Native 0.81, Expo SDK 54, TypeScript, Expo Router, Axios, expo-notifications |
| **Infra** | Docker (PostgreSQL local e imagem da API), Jenkins, EAS Build |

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
| `JWT_SECRET` | Chave longa e aleatória para assinar os tokens |
| `CLOUDINARY_URL` | `cloudinary://<api_key>:<api_secret>@<cloud_name>` (Console do Cloudinary > Settings > API Keys) |

Testes: `./mvnw test`. Com `CLOUDINARY_URL` definida, também roda um teste de integração que envia e apaga uma imagem na pasta `vitta/test`.

> [!NOTE]
> Os perfis de acesso (roles) ainda não são criados automaticamente num banco novo.

### App

Pré-requisitos: Node.js e um emulador Android ou o app Expo Go no celular.

```sh
cd vittaFrontend
cp .env.example .env    # EXPO_PUBLIC_API_URL: http://10.0.2.2:8407 (emulador) ou http://<IP-do-PC>:8407 (celular)
npm install
npx expo start
```

## 📚 Documentação da API

Com o backend rodando no profile `dev`, a documentação interativa fica em **http://localhost:8407/swagger-ui.html**. Todas as rotas exigem token JWT, exceto cadastro, login, renovação da sessão (`/api/auth/refresh`) e logout.
