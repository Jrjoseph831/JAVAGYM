# JAVA GYM

Local-first Java coding trainer: load a card, edit starter code, and grade with compile + JUnit tests.

## Prerequisites
- Java 21 (JDK) installed and on `PATH`
- Node.js 18+ (npm included)

## Run (Dev)

### Backend
```bash
cd backend
./mvnw spring-boot:run
```
`mvnw` downloads Maven automatically, so a system-wide Maven install is not required.

### Frontend
```bash
cd frontend
npm install
npm run dev
```
Vite proxies `/api` calls to `http://localhost:8080`.

## Tests
- Backend: `cd backend && ./mvnw test`
- Frontend build: `cd frontend && npm run build`

## Verification Checklist (Packs + Sections v1)
1. Start backend and frontend.
2. Visit `http://localhost:5173` and click "Continue Workout".
3. Pack Intro appears; click "Start Pack".
4. Flip to "Code" and click "Check" without changes: should FAIL and show terminal output + issues.
5. Fix the code and click "Check": should PASS and progress through the pack.
6. Finish the pack (including finisher set): "Pack Cleared" splash appears.
7. Clear both packs in the section: "Section Test" appears; start it and pass all test cards to see "Section Complete".

