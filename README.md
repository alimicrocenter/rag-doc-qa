# RAG Doc Q&A

Upload a PDF, ask questions about it, and get answers that show the pages they came from.

**[Open the live app](https://rag-doc-qa-navy.vercel.app)**, create an account with any email (nothing is sent to it) and click "Use the demo PDF". The free server sleeps when nobody uses it, so the first visit can take a minute or two. Please don't upload private documents.

![Chat: an answer about two PDFs, with one source opened](docs/chat.png)

## Features

- **Answers only from your documents.** If the search finds nothing, the app says it doesn't know instead of letting the model guess.
- **Sources.** The model must cite the passages it used. Click one to read it, with its page number.
- **Hybrid search.** Vectors find passages with a similar meaning. A code or a name has hardly any meaning, so PostgreSQL's full-text search also looks for the rare words of a question, such as the error code "E07".
- **Comparing documents.** Choose up to 4 PDFs. Each one gets its own search, so a long PDF can't push the others out of the answer.
- **Arabic PDFs.** A PDF stores an Arabic line in pieces, so numbers easily end up in the wrong place. The app first sorts the letters by their position on the page. Ask in Arabic or English.
- **A real chat.** Answers appear word by word, and old chats can be reopened. A follow-up like "How often?" is first rewritten into a complete question, so the search finds the right text.
- **Private accounts.** Every passage is saved with its owner, and each search looks only at the user's own.
- **Limits.** PDFs can have up to 20 MB and 300 pages. Scans without text don't work yet.

![Documents page: two PDFs that are ready for questions](docs/documents.png)

## Architecture

```mermaid
flowchart TB
    web["React app<br/>(Vercel)"] -->|"PDFs and questions"| api["Spring Boot API<br/>(Render)"]
    api -->|"PDF files"| files[("Storage<br/>(Supabase)")]
    api -->|"users, chats, vectors"| db[("PostgreSQL<br/>(Supabase)")]
    api -->|"embeddings, answers"| ai["AI models<br/>(Cloudflare)"]
```

On your own computer, Ollama replaces Cloudflare and Docker runs the database. Every push to `main` updates the live app.

## How it works

RAG means retrieval-augmented generation: the app first finds the right pieces of text (chunks), and then the model answers only from them.

```mermaid
flowchart TB
    subgraph upload["Upload a PDF"]
        direction LR
        pdf["PDF"] --> text["Read the text<br/>of each page"] --> chunks["Split it<br/>into chunks"] --> vectors["Turn chunks<br/>into vectors"]
    end
    subgraph ask["Ask a question"]
        direction LR
        question["Question"] --> search["Find chunks by<br/>meaning and word"] --> model["Model answers<br/>from them"] --> answer["Answer<br/>+ sources"]
    end
    upload --> db[("PostgreSQL<br/>+ pgvector")] --> ask
```

## Technology choices

| Technology | Why |
|---|---|
| Java 21, Spring Boot 4, Spring AI 2 | Spring AI has one interface for many AI providers. Using Cloudflare instead of Ollama for the live app took a few settings, one dependency and one small class. |
| PostgreSQL + pgvector | Users, chats and vectors are in one database, so a document and its vectors are deleted together. It also has a full-text search, so the app needs no separate vector database or search engine. |
| bge-m3 (makes the vectors) | It knows many languages: an Arabic question finds the right page of an English PDF. Ollama and Cloudflare both offer it. |
| Ollama and Cloudflare Workers AI | Ollama is free and runs on your own computer. The live app needs a model that is always online, and Cloudflare has a free daily amount. |
| Supabase | Render's free server loses its files at every restart, so Supabase keeps the database and the PDFs. |
| Server-Sent Events | The answer flows only from the server to the browser, so normal HTTP is enough and WebSockets aren't needed. |
| JWT | The website and the API are on different domains. A token in a header works there without cookies or sessions. |
| React 19, TypeScript, Tailwind CSS | TypeScript finds a wrong field name during the build, before a user does. Tailwind keeps a component's styles in the same file. |

## Run it on your computer

You need [Java](https://adoptium.net) 21 or newer, [Node.js](https://nodejs.org) 22.22 or newer, [Docker](https://www.docker.com), [Ollama](https://ollama.com) and a free [Supabase](https://supabase.com) project, which stores the PDF files.

1. Get the code, download the AI models (about 8 GB) and start the database:

   ```bash
   git clone https://github.com/alimicrocenter/rag-doc-qa.git
   cd rag-doc-qa
   ollama pull bge-m3
   ollama pull qwen3.5:9b
   docker compose up -d
   ```

2. In Supabase, open **Storage** and create a bucket named `documents`. Leave **Public bucket** off.

3. Copy `backend/.env.example` to `backend/.env` and fill in three values:

   - `JWT_SECRET`: any random text with at least 32 characters
   - `SUPABASE_URL`: replace `PROJECT-REF` with your project's ID, which is in the address of its dashboard page
   - `SUPABASE_SECRET_KEY`: the key that starts with `sb_secret_`, under **Settings → API Keys**

4. Start the backend:

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

5. Start the frontend in a second terminal, then open http://localhost:5173:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

## Tests

```bash
cd backend
./mvnw test
```

Unit tests (JUnit, Mockito) cover login, documents, search, chat and the splitting into chunks. One integration test starts a real PostgreSQL in Docker and checks that a user can't find another user's document. Without Docker, it is skipped.

The prompt was tested on the local model with [12 tricky cases](backend/eval/results/<your new file>.md), for example an answer that isn't in the PDF, an Arabic question, or a request to ignore the rules. [See the answers](	the name of your new result file).