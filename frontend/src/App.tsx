import { useEffect, useMemo, useRef, useState } from 'react';
import Editor from '@monaco-editor/react';
import type { OnMount } from '@monaco-editor/react';
import type * as monaco from 'monaco-editor';
import { Terminal } from 'xterm';
import './App.css';

type StarterFile = {
  path: string;
  content: string;
};

type Card = {
  cardId: string;
  title: string;
  description: string;
  exampleSnippet: string;
  starterFiles: StarterFile[];
};

type CompileError = {
  path: string;
  line?: number;
  col?: number;
  message: string;
};

type TestFailure = {
  testName: string;
  message: string;
};

type TestSummary = {
  passed: number;
  failed: number;
  failures: TestFailure[];
};

type GradeResponse = {
  status: 'PASS' | 'FAIL';
  compileErrors: CompileError[];
  testSummary: TestSummary;
  console: string[];
  ruleViolations: string[];
};

type WorkoutStateDto = {
  sectionId: string;
  packId: string;
  packStatus: string;
  mode: 'PACK' | 'SECTION_TEST' | 'REMEDIAL';
  cardIndex: number;
  totalCards: number;
  packTitle: string;
  finisherNeeded: number;
  finisherPasses: number;
  finisherActive: boolean;
  finisherIndex: number;
  finisherTotal: number;
  attempts: number;
  fails: number;
  bestMs: number;
  avgMs: number;
  sectionTestStatus: string;
  sectionTestIndex: number;
  sectionTestTotal: number;
  remedialIndex: number;
  remedialTotal: number;
  nextPackId?: string | null;
  nextPackTitle?: string | null;
};

type WorkoutResponse = {
  state: WorkoutStateDto;
  card: Card;
  grade?: GradeResponse | null;
  uiEvent: string;
};

type PackDto = {
  packId: string;
  sectionId: string;
  title: string;
  description: string;
  order: number;
  cardIds: string[];
  finisherCount: number;
  targetSeconds: number;
};

type Screen =
  | 'home'
  | 'packIntro'
  | 'player'
  | 'packComplete'
  | 'sectionTestIntro'
  | 'sectionTest'
  | 'sectionComplete';

function App() {
  const [screen, setScreen] = useState<Screen>('home');
  const [workout, setWorkout] = useState<WorkoutResponse | null>(null);

  const [viewMode, setViewMode] = useState<'card' | 'code'>('card');
  const [leftCollapsed, setLeftCollapsed] = useState(false);
  const [showExample, setShowExample] = useState(true);
  const [activeFilePath, setActiveFilePath] = useState<string>('');
  const [fileContents, setFileContents] = useState<Record<string, string>>({});
  const [initialFileContents, setInitialFileContents] = useState<Record<string, string>>({});

  const [compileErrors, setCompileErrors] = useState<CompileError[]>([]);
  const [testFailures, setTestFailures] = useState<TestFailure[]>([]);
  const [ruleViolations, setRuleViolations] = useState<string[]>([]);
  const [testSummary, setTestSummary] = useState<TestSummary | null>(null);
  const [status, setStatus] = useState<'PASS' | 'FAIL' | null>(null);
  const [isChecking, setIsChecking] = useState(false);
  const [lastResultWasPass, setLastResultWasPass] = useState(false);
  const [terminalOpen, setTerminalOpen] = useState(false);
  const [issuesOpen, setIssuesOpen] = useState(false);
  const [lastConsoleLines, setLastConsoleLines] = useState<string[]>([]);

  const [activePack, setActivePack] = useState<PackDto | null>(null);

  const attemptStartRef = useRef<number>(Date.now());
  const monacoRef = useRef<typeof monaco | null>(null);
  const editorRef = useRef<monaco.editor.IStandaloneCodeEditor | null>(null);
  const terminalRef = useRef<Terminal | null>(null);
  const terminalContainerRef = useRef<HTMLDivElement | null>(null);

  const currentCard = workout?.card ?? null;

  const playKey = useMemo(() => {
    if (!workout) return '';
    const s = workout.state;
    if (s.mode === 'PACK') {
      if (s.finisherActive) {
        return `${s.sectionId}|${s.packId}|PACK|FINISHER|${s.finisherIndex}|${workout.card.cardId}`;
      }
      return `${s.sectionId}|${s.packId}|PACK|CARD|${s.cardIndex}|${workout.card.cardId}`;
    }
    if (s.mode === 'REMEDIAL') {
      return `${s.sectionId}|${s.packId}|REMEDIAL|${s.remedialIndex}|${workout.card.cardId}`;
    }
    return `${s.sectionId}|${s.packId}|SECTION_TEST|${s.sectionTestIndex}|${workout.card.cardId}`;
  }, [workout]);

  const codeForActiveFile = useMemo(() => {
    if (!activeFilePath) return '';
    return fileContents[activeFilePath] ?? '';
  }, [activeFilePath, fileContents]);

  const showConsole = (lines: string[]) => {
    setLastConsoleLines(lines);
    const term = terminalRef.current;
    if (!term) return;
    term.clear();
    if (lines.length > 0) {
      lines.forEach((line) => term.writeln(line));
    }
    term.scrollToBottom();
  };

  useEffect(() => {
    if (!terminalContainerRef.current) return;
    const term = new Terminal({ convertEol: true, fontFamily: 'JetBrains Mono, Menlo, monospace', fontSize: 12 });
    term.open(terminalContainerRef.current);
    terminalRef.current = term;
    return () => term.dispose();
  }, []);

  useEffect(() => {
    const term = terminalRef.current;
    if (!term) return;
    if (!terminalOpen) return;
    term.refresh(0, Math.max(0, term.rows - 1));
  }, [terminalOpen]);

  useEffect(() => {
    // If the terminal wasn't ready at the time output arrived, render the latest output when it is.
    const term = terminalRef.current;
    if (!term) return;
    if (lastConsoleLines.length === 0) return;
    term.clear();
    lastConsoleLines.forEach((line) => term.writeln(line));
    term.scrollToBottom();
  }, [lastConsoleLines]);

  useEffect(() => {
    // Default to maximum IDE space when entering Code mode, but keep it user-toggleable via handles.
    if (viewMode === 'code') {
      setLeftCollapsed(true);
    }
  }, [viewMode]);

  const handleEditorMount: OnMount = (editor, monacoInstance) => {
    editorRef.current = editor;
    monacoRef.current = monacoInstance;
  };

  useEffect(() => {
    const editor = editorRef.current;
    const monacoInstance = monacoRef.current;
    if (!editor || !monacoInstance) return;
    const model = editor.getModel();
    if (!model) return;
    const markers = compileErrors
      .filter((e) => isSameFile(e.path, activeFilePath))
      .map((error) => ({
        severity: monacoInstance.MarkerSeverity.Error,
        startLineNumber: error.line ?? 1,
        startColumn: error.col ?? 1,
        endLineNumber: error.line ?? 1,
        endColumn: (error.col ?? 1) + 1,
        message: error.message,
      }));
    monacoInstance.editor.setModelMarkers(model, 'java-gym', markers);
  }, [compileErrors, activeFilePath]);

  const resetDiagnostics = () => {
    setCompileErrors([]);
    setTestFailures([]);
    setRuleViolations([]);
    setTestSummary(null);
    setStatus(null);
    setLastResultWasPass(false);
    setIssuesOpen(false);
  };

  const loadCardIntoEditor = (card: Card) => {
    const files = card.starterFiles ?? [];
    const initial: Record<string, string> = {};
    files.forEach((f) => {
      initial[f.path] = f.content;
    });
    setInitialFileContents(initial);
    setFileContents(initial);
    setActiveFilePath(files[0]?.path ?? '');
    attemptStartRef.current = Date.now();
    resetDiagnostics();
    showConsole([]);
  };

  useEffect(() => {
    if (!workout?.card) return;
    loadCardIntoEditor(workout.card);
    setViewMode('card');
    setShowExample(true);
    setLeftCollapsed(true);
    setIssuesOpen(false);
    setTerminalOpen(false);
    setLastConsoleLines([]);
  }, [playKey]);

  useEffect(() => {
    if (!workout) return;
    const { sectionId, packId } = workout.state;
    fetch(`/api/structure/sections/${encodeURIComponent(sectionId)}/packs`)
      .then((res) => res.ok ? res.json() : Promise.reject(new Error(`status ${res.status}`)))
      .then((packs: PackDto[]) => {
        const found = packs.find((p) => p.packId === packId) ?? null;
        setActivePack(found);
      })
      .catch(() => setActivePack(null));
  }, [workout?.state?.sectionId, workout?.state?.packId]);

  const handleContinue = async () => {
    try {
      const res = await fetch('/api/workout/state');
      if (!res.ok) throw new Error(`status ${res.status}`);
      const data: WorkoutResponse = await res.json();
      setWorkout(data);

      if (data.uiEvent === 'PACK_INTRO') {
        setScreen('packIntro');
      } else if (data.uiEvent === 'SECTION_TEST_INTRO') {
        setScreen('sectionTestIntro');
      } else if (data.state.mode === 'SECTION_TEST' || data.state.mode === 'REMEDIAL') {
        setScreen('sectionTest');
      } else {
        setScreen('player');
      }
    } catch (e: unknown) {
      showConsole([`unable to load workout: ${toErrorMessage(e)}`]);
    }
  };

  const handleStartPack = async () => {
    if (!workout) return;
    try {
      const res = await fetch('/api/workout/start', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sectionId: workout.state.sectionId, packId: workout.state.packId }),
      });
      if (!res.ok) throw new Error(`status ${res.status}`);
      const data: WorkoutResponse = await res.json();
      setWorkout(data);
      setScreen('player');
    } catch (e: unknown) {
      showConsole([`unable to start pack: ${toErrorMessage(e)}`]);
    }
  };

  const handleReset = () => {
    if (!activeFilePath) return;
    const initial = initialFileContents[activeFilePath] ?? '';
    setFileContents((prev) => ({ ...prev, [activeFilePath]: initial }));
    resetDiagnostics();
    setTerminalOpen(false);
    showConsole([]);
  };

  const jumpToError = (error: CompileError) => {
    const editor = editorRef.current;
    if (!editor) return;
    if (error.path && !isSameFile(error.path, activeFilePath)) {
      const match = Object.keys(fileContents).find((p) => isSameFile(p, error.path));
      if (match) setActiveFilePath(match);
    }
    const line = error.line ?? 1;
    const col = error.col ?? 1;
    editor.revealPositionInCenter({ lineNumber: line, column: col });
    editor.setPosition({ lineNumber: line, column: col });
    editor.focus();
  };

  const handleCheck = async () => {
    if (!workout) return;
    if (!activeFilePath) return;

    setIsChecking(true);
    const elapsedMs = Date.now() - attemptStartRef.current;
    try {
      const body = {
        sectionId: workout.state.sectionId,
        packId: workout.state.packId,
        cardId: workout.card.cardId,
        files: Object.entries(fileContents).map(([path, content]) => ({ path, content })),
        elapsedMs,
      };

      const endpoint =
        workout.state.mode === 'SECTION_TEST' || workout.state.mode === 'REMEDIAL'
          ? '/api/section-test/submit'
          : '/api/workout/submit';

      const response = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });
      if (!response.ok) {
        const text = await response.text();
        showConsole([`grade failed: ${response.status}`, text]);
        setIsChecking(false);
        return;
      }

      const data: WorkoutResponse = await response.json();
      setWorkout(data);

      const grade = data.grade ?? null;
      setCompileErrors(grade?.compileErrors ?? []);
      setTestFailures(grade?.testSummary?.failures ?? []);
      setTestSummary(grade?.testSummary ?? null);
      setStatus(grade?.status ?? null);
      setRuleViolations(grade?.ruleViolations ?? []);
      setLastResultWasPass(grade?.status === 'PASS' && (grade?.testSummary?.failed ?? 0) === 0);
      showConsole(grade?.console ?? []);

      const nextHasIssues =
        (grade?.compileErrors?.length ?? 0) > 0 ||
        (grade?.testSummary?.failed ?? 0) > 0 ||
        (grade?.ruleViolations?.length ?? 0) > 0;
      setIssuesOpen(nextHasIssues);
      setTerminalOpen((grade?.console?.length ?? 0) > 0);

      if (data.uiEvent === 'PACK_COMPLETE') {
        setScreen('packComplete');
      } else if (data.uiEvent === 'SECTION_COMPLETE') {
        setScreen('sectionComplete');
      } else if (data.state.mode === 'SECTION_TEST' || data.state.mode === 'REMEDIAL') {
        setScreen('sectionTest');
      } else {
        setScreen('player');
      }
    } catch (e: unknown) {
      showConsole([`unable to grade: ${toErrorMessage(e)}`]);
    } finally {
      setIsChecking(false);
    }
  };

  const handleNext = async () => {
    if (!lastResultWasPass) return;
    resetDiagnostics();
    showConsole(['continuing...']);
    try {
      const res = await fetch('/api/workout/state');
      if (!res.ok) throw new Error(`status ${res.status}`);
      const data: WorkoutResponse = await res.json();
      setWorkout(data);

      if (data.uiEvent === 'PACK_INTRO') {
        setScreen('packIntro');
      } else if (data.uiEvent === 'SECTION_TEST_INTRO') {
        setScreen('sectionTestIntro');
      } else if (data.uiEvent === 'PACK_COMPLETE') {
        setScreen('packComplete');
      } else if (data.uiEvent === 'SECTION_COMPLETE') {
        setScreen('sectionComplete');
      } else if (data.state.mode === 'SECTION_TEST' || data.state.mode === 'REMEDIAL') {
        setScreen('sectionTest');
      } else {
        setScreen('player');
      }
    } catch (e: unknown) {
      showConsole([`unable to continue: ${toErrorMessage(e)}`]);
    }
  };

  const handleNextPack = async () => {
    if (!workout) return;
    const nextPackId = workout.state.nextPackId;
    if (!nextPackId) {
      // Might be end of section; ask backend for latest state and route.
      await handleContinue();
      return;
    }
    try {
      const res = await fetch('/api/workout/start', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sectionId: workout.state.sectionId, packId: nextPackId }),
      });
      if (!res.ok) throw new Error(`status ${res.status}`);
      const data: WorkoutResponse = await res.json();
      setWorkout(data);
      setScreen('packIntro');
    } catch (e: unknown) {
      showConsole([`unable to start next pack: ${toErrorMessage(e)}`]);
    }
  };

  const handleStartSectionTest = async () => {
    try {
      const res = await fetch('/api/section-test/start', { method: 'POST' });
      if (!res.ok) throw new Error(`status ${res.status}`);
      const data: WorkoutResponse = await res.json();
      setWorkout(data);
      setScreen('sectionTest');
    } catch (e: unknown) {
      showConsole([`unable to start section test: ${toErrorMessage(e)}`]);
    }
  };

  const renderLeftPanel = () => {
    if (!currentCard) {
      return <div className="card-panel"><p>Loading...</p></div>;
    }
    return (
      <div className="card-panel">
        <div className="side-top">
          <div className="side-brand">JAVA GYM</div>
          <button type="button" className="panel-collapse" onClick={() => setLeftCollapsed(true)} title="Hide sidebar">
            {'<'}
          </button>
        </div>

        {workout && (
          <div className="side-pack">
            <div className="side-pack-title">{workout.state.packTitle}</div>
            <div className="side-pack-sub">
              {workout.state.sectionId} - {workout.state.mode.replace('_', ' ')}
            </div>
          </div>
        )}

        <div className="side-card">
          <div className="side-card-title">{currentCard.title}</div>
          <div className="side-card-desc">{currentCard.description}</div>
          <button type="button" className="side-card-button" onClick={() => setViewMode('card')}>
            Open Flashcard
          </button>
        </div>
      </div>
    );
  };

  const renderIssues = () => (
    <div className="issues-panel">
      <h3>Issues</h3>
      {compileErrors.length === 0 && testFailures.length === 0 && ruleViolations.length === 0 ? (
        <p>No issues.</p>
      ) : (
        <>
          {ruleViolations.map((rule, index) => (
            <div key={`rule-${index}`} className="issue">
              <strong>Drill rule:</strong> {rule}
            </div>
          ))}
          {compileErrors.map((error, index) => (
            <button key={`compile-${index}`} type="button" className="issue" onClick={() => jumpToError(error)}>
              <strong>Compile:</strong> {error.message}{' '}
              <span>
                {error.path}:{error.line ?? '?'}:{error.col ?? '?'}
              </span>
            </button>
          ))}
          {testFailures.map((failure, index) => (
            <button key={`test-${index}`} type="button" className="issue" onClick={() => terminalRef.current?.scrollToBottom()}>
              <strong>Test:</strong> {failure.testName} - {failure.message}
            </button>
          ))}
        </>
      )}
    </div>
  );

  const renderCodeMode = () => {
    const filePaths = Object.keys(fileContents);
    const hasIssues = compileErrors.length > 0 || testFailures.length > 0 || ruleViolations.length > 0;
    const hasConsole = lastConsoleLines.length > 0;
    return (
      <div className="code-mode">
        <div className="editor-header">
          <div className="file-tabs">
            {filePaths.map((path) => (
              <button
                key={path}
                type="button"
                className={path === activeFilePath ? 'active' : ''}
                onClick={() => setActiveFilePath(path)}
              >
                {basename(path)}
              </button>
            ))}
          </div>
          <div className="editor-actions">
            <button type="button" onClick={handleReset} disabled={!activeFilePath}>
              Reset
            </button>
            <button type="button" onClick={handleCheck} disabled={!workout || isChecking}>
              {isChecking ? 'Checking...' : 'Check'}
            </button>
            <button type="button" onClick={handleNext} disabled={!lastResultWasPass}>
              Next
            </button>
          </div>
        </div>
        <div className="editor-area">
          <Editor
            height="100%"
            language="java"
            theme="vs-dark"
            value={codeForActiveFile}
            onChange={(value) => {
              const next = value ?? '';
              setFileContents((prev) => ({ ...prev, [activeFilePath]: next }));
            }}
            onMount={handleEditorMount}
            options={{
              minimap: { enabled: false },
              fontSize: 14,
              automaticLayout: true,
            }}
          />
        </div>

        <div className="bottom-rail">
          <div className="bottom-status">
            <span className={`status-pill ${status === 'PASS' ? 'pass' : status ? 'fail' : ''}`}>
              {status ? status : 'Not graded'}
            </span>
            {testSummary && (
              <span className="status-summary">
                Tests: {testSummary.passed} passed - {testSummary.failed} failed
              </span>
            )}
          </div>
          <div className="bottom-actions">
            {hasIssues && (
              <button type="button" className="pill" onClick={() => setIssuesOpen((v) => !v)}>
                Issues
              </button>
            )}
            {hasConsole && (
              <button type="button" className="pill" onClick={() => setTerminalOpen((v) => !v)}>
                Terminal
              </button>
            )}
            <button type="button" className="pill ghost" onClick={() => setViewMode('card')}>
              Flashcard
            </button>
          </div>
        </div>

        <div className="sheets">
          <div className={`sheet ${terminalOpen ? 'open' : ''}`}>
            <div className="sheet-header">
              <div className="sheet-title">Terminal</div>
              <button type="button" className="sheet-close" onClick={() => setTerminalOpen(false)} aria-label="Close terminal">
                X
              </button>
            </div>
            <div ref={terminalContainerRef} className="terminal-container" />
          </div>

          {hasIssues && (
            <div className={`sheet ${issuesOpen ? 'open' : ''}`}>
              <div className="sheet-header">
                <div className="sheet-title">Issues</div>
                <button type="button" className="sheet-close" onClick={() => setIssuesOpen(false)} aria-label="Close issues">
                  X
                </button>
              </div>
              {renderIssues()}
            </div>
          )}
        </div>
      </div>
    );
  };

  const renderRightPanel = () => {
    return (
      <div className="workspace-panel">
        <div className="workspace-main">{renderCodeMode()}</div>

        {viewMode === 'card' && currentCard && (
          <div className="overlay" role="dialog" aria-modal="true">
            <div className="overlay-scrim" onClick={() => setViewMode('code')} />
            <div className="flashcard">
              <div className="flashcard-body">
                <div className="flashcard-title">{currentCard.title}</div>
                <div className="flashcard-subtitle">{currentCard.description}</div>
                {showExample && currentCard.exampleSnippet ? (
                  <pre className="flashcard-snippet">
                    <code>{currentCard.exampleSnippet}</code>
                  </pre>
                ) : null}
              </div>
              <div className="flashcard-actions">
                {currentCard.exampleSnippet ? (
                  <button type="button" className="pill ghost" onClick={() => setShowExample((v) => !v)}>
                    {showExample ? 'Hide Example' : 'Show Example'}
                  </button>
                ) : null}
                <button type="button" className="pill primary-pill" onClick={() => setViewMode('code')}>
                  Start Coding
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  };

  if (screen === 'home') {
    return (
      <div className="app-shell app-home">
        <div className="home-card">
          <h1>JAVA GYM</h1>
          <button type="button" className="primary" onClick={handleContinue}>
            Continue Workout
          </button>
        </div>
      </div>
    );
  }

  if (screen === 'packIntro') {
    return (
      <div className="app-shell app-home">
        <div className="home-card">
          <h1>{workout?.state?.packTitle ?? 'Pack'}</h1>
          <p className="coach-note">{activePack?.description ?? ''}</p>
          <button type="button" className="primary" onClick={handleStartPack} disabled={!workout}>
            Start Pack
          </button>
        </div>
      </div>
    );
  }

  if (screen === 'packComplete') {
    const s = workout?.state;
    const bestSeconds = s && s.bestMs > 0 && s.bestMs < Number.MAX_SAFE_INTEGER ? (s.bestMs / 1000).toFixed(2) : '-';
    const avgSeconds = s ? (s.avgMs / 1000).toFixed(2) : '-';
    return (
      <div className="app-shell app-home">
        <div className="home-card">
          <h1>Pack Cleared</h1>
          {s && (
            <div className="stats">
              <div>Attempts: {s.attempts}</div>
              <div>Failures: {s.fails}</div>
              <div>Best: {bestSeconds}s</div>
              <div>Avg: {avgSeconds}s</div>
            </div>
          )}
          <button type="button" className="primary" onClick={handleNextPack} disabled={!workout}>
            Next Pack
          </button>
        </div>
      </div>
    );
  }

  if (screen === 'sectionTestIntro') {
    return (
      <div className="app-shell app-home">
        <div className="home-card">
          <h1>Section Test</h1>
          <p className="coach-note">Quick check: you must pass all test cards to unlock the next section.</p>
          <button type="button" className="primary" onClick={handleStartSectionTest}>
            Start Test
          </button>
        </div>
      </div>
    );
  }

  if (screen === 'sectionComplete') {
    return (
      <div className="app-shell app-home">
        <div className="home-card">
          <h1>Section Complete</h1>
          <button type="button" className="primary" onClick={handleContinue}>
            Continue
          </button>
        </div>
      </div>
    );
  }

  // player + sectionTest share the same layout.
  return (
    <div className={`app-container ${leftCollapsed ? 'code-focus left-collapsed' : ''}`}>
      {leftCollapsed ? (
        <button type="button" className="sidebar-handle" onClick={() => setLeftCollapsed(false)} title="Show sidebar">
          {'>'}
        </button>
      ) : (
        renderLeftPanel()
      )}
      {renderRightPanel()}
    </div>
  );
}

function isSameFile(a: string, b: string) {
  if (!a || !b) return false;
  const norm = (s: string) => s.replaceAll('\\', '/');
  const aa = norm(a);
  const bb = norm(b);
  return aa === bb || aa.endsWith(bb) || bb.endsWith(aa);
}

function basename(path: string) {
  const parts = path.replaceAll('\\', '/').split('/');
  return parts[parts.length - 1] ?? path;
}

function toErrorMessage(e: unknown) {
  if (e instanceof Error) return e.message;
  return String(e);
}

export default App;
