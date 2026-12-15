import React, { useState, useEffect, useCallback } from 'react';
import { useParams } from 'react-router-dom';
import Editor from '@monaco-editor/react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { Group, Panel, Separator } from 'react-resizable-panels';
import { Fetch, getAccessToken } from '../api/httpClient';
import { useNotification } from '../components/shared/NotificationProvider';
import {
  Play,
  Send,
  Timer,
  ChevronDown,
  ChevronRight,
  ChevronLeft,
  ChevronUp,
  Plus,
  Trash2,
  LayoutTemplate,
  Loader2,
  CheckCircle2,
  XCircle,
  EyeOff,
  Eye,
  RotateCcw
} from 'lucide-react';
import { useStreak } from '../context/StreakContext';

const FALLBACK_TEMPLATES = {
  java: `import java.util.*;\n\npublic class Solution {\n    // Write your solution method here\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // Read input and call solution method\n    }\n}`,
  python: `import sys\n\n# Write your solution function here\n\ndef main():\n    data = sys.stdin.read().splitlines()\n    # Parse input and call solution function\n\nif __name__ == "__main__":\n    main()`,
  cpp: `#include <bits/stdc++.h>\nusing namespace std;\n\n// Write your solution function here\n\nint main() {\n    ios::sync_with_stdio(false);\n    cin.tie(nullptr);\n    // Read input and call solution function\n    return 0;\n}`,
  javascript: `const fs = require('fs');\n\n// Write your solution function here\n\nfunction main() {\n    const input = fs.readFileSync(0, 'utf8').trim();\n    // Parse input and call solution function\n}\n\nmain();`
};

const MAIN_PLACEHOLDER = {
  java: '// [main method hidden — click "Show Main" to view]',
  cpp: '// [main() hidden — click "Show Main" to view]',
  javascript: '// [main() hidden — click "Show Main" to view]'
};

/**
 * Finds the exact start and end (inclusive of matching closing '}') of the main block
 * for brace-delimited languages (java, cpp, javascript), skipping strings and comments.
 */
const findBraceMainSpan = (source, lang) => {
  if (!source) return null;

  const signatureRegex =
    lang === 'java'
      ? /public\s+static\s+void\s+main\s*\([^)]*\)/
      : lang === 'cpp'
      ? /\bint\s+main\s*\([^)]*\)/
      : /\bfunction\s+main\s*\([^)]*\)/;

  const sigMatch = signatureRegex.exec(source);
  if (!sigMatch) return null;

  const startIndex = sigMatch.index;
  let i = sigMatch.index + sigMatch[0].length;

  // Advance to the opening '{' of main
  while (i < source.length && source[i] !== '{') {
    if (source[i] === ';') return null; // Forward declaration, not a body
    i++;
  }
  if (i >= source.length || source[i] !== '{') return null;

  let depth = 0;
  let inSingleQuote = false;
  let inDoubleQuote = false;
  let inLineComment = false;
  let inBlockComment = false;

  for (; i < source.length; i++) {
    const ch = source[i];
    const next = source[i + 1];

    if (inLineComment) {
      if (ch === '\n') inLineComment = false;
      continue;
    }
    if (inBlockComment) {
      if (ch === '*' && next === '/') {
        inBlockComment = false;
        i++;
      }
      continue;
    }
    if (inSingleQuote) {
      if (ch === '\\') {
        i++;
      } else if (ch === "'") {
        inSingleQuote = false;
      }
      continue;
    }
    if (inDoubleQuote) {
      if (ch === '\\') {
        i++;
      } else if (ch === '"') {
        inDoubleQuote = false;
      }
      continue;
    }

    if (ch === '/' && next === '/') {
      inLineComment = true;
      i++;
      continue;
    }
    if (ch === '/' && next === '*') {
      inBlockComment = true;
      i++;
      continue;
    }
    if (ch === "'") {
      inSingleQuote = true;
      continue;
    }
    if (ch === '"') {
      inDoubleQuote = true;
      continue;
    }

    if (ch === '{') {
      depth++;
    } else if (ch === '}') {
      depth--;
      if (depth === 0) {
        return { start: startIndex, end: i + 1 };
      }
    }
  }

  return null;
};

const stripMainBlock = (source, lang) => {
  if (!source) return '';

  if (lang === 'python') {
    return source
      .replace(/def\s+main\s*\([\s\S]*?(?=\nif\s+__name__\s*==|$)/m, '# [main() hidden — click "Show Main" to view]\n')
      .replace(/if\s+__name__\s*==\s*['"]__main__['"]\s*:[\s\S]*$/m, '')
      .trim();
  }

  const span = findBraceMainSpan(source, lang);
  if (!span) return source;

  const placeholder = MAIN_PLACEHOLDER[lang] || '// [main hidden — click "Show Main" to view]';
  return `${source.slice(0, span.start)}${placeholder}${source.slice(span.end)}`;
};

const ProblemWorkspace = () => {
  const { id } = useParams();
  const isAuthenticated = Boolean(getAccessToken());
  const { refreshStreak } = useStreak();
  const { notify } = useNotification();

  const [problem, setProblem] = useState(null);
  const [isLoadingProblem, setIsLoadingProblem] = useState(true);
  const [problemError, setProblemError] = useState('');

  const [leftPanelOpen, setLeftPanelOpen] = useState(true);
  const [bottomPanelOpen, setBottomPanelOpen] = useState(true);
  const [activeIoTab, setActiveIoTab] = useState('input');

  const [isMobile, setIsMobile] = useState(false);

  const [language, setLanguage] = useState('java');
  const [templatesByLang, setTemplatesByLang] = useState({ ...FALLBACK_TEMPLATES });
  const [fullCodeByLang, setFullCodeByLang] = useState({ ...FALLBACK_TEMPLATES });
  const [solvedLangs, setSolvedLangs] = useState(() => new Set());
  const [hideMain, setHideMain] = useState(false);

  const [isRunning, setIsRunning] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [runResult, setRunResult] = useState(null);
  const [submitResult, setSubmitResult] = useState(null);

  const [time, setTime] = useState(0);
  const [timerRunning, setTimerRunning] = useState(false);

  const [testCases, setTestCases] = useState([
    { id: 1, name: 'Case 1', input: '', expectedOutput: '' }
  ]);
  const [activeCaseId, setActiveCaseId] = useState(1);
  const activeTestCase = testCases.find(tc => tc.id === activeCaseId) || testCases[0];

  const [isDark, setIsDark] = useState(document.documentElement.classList.contains('dark'));

  const getBaseUrl = () =>
    BACKEND_BASE_URL.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL}/`;

  const getAuthHeaders = () => {
    const token = localStorage.getItem('token');
    return {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    };
  };

  useEffect(() => {
    const observer = new MutationObserver(() => {
      setIsDark(document.documentElement.classList.contains('dark'));
    });
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] });

    const checkMobile = () => setIsMobile(window.innerWidth < 1024);
    checkMobile();
    window.addEventListener('resize', checkMobile);

    return () => {
      observer.disconnect();
      window.removeEventListener('resize', checkMobile);
    };
  }, []);

  const applyAcceptedCodeIfSolved = useCallback(async (problemId, lang, baseTemplates) => {
    if (!getAccessToken() || !problemId) return;

    try {
      const res = await Fetch(
        `api/problems/${problemId}/accepted-code?language=${encodeURIComponent(lang)}`
      );
      if (res.ok) {
        const accepted = await res.json();
        if (accepted?.solved && typeof accepted.code === 'string') {
          const matchedLang = (accepted.language || lang).toLowerCase();
          setSolvedLangs(prev => new Set(prev).add(matchedLang));
          setFullCodeByLang(prev => ({
            ...baseTemplates,
            ...prev,
            [matchedLang]: accepted.code
          }));
        }
      }
    } catch (err) {
      console.error('Failed to check accepted solution:', err);
    }
  }, []);

  useEffect(() => {
    const fetchProblem = async () => {
      if (!id) return;
      setIsLoadingProblem(true);
      setProblemError('');
      setRunResult(null);
      setSubmitResult(null);
      setSolvedLangs(new Set());

      try {
        const response = await Fetch(
          `api/problems/${id}`,
          {},
          { allowRefresh: Boolean(getAccessToken()) }
        );

        if (!response.ok) {
          throw new Error('Could not load problem details from server.');
        }

        const data = await response.json();
        setProblem(data);

        const nextTemplates = {
          java: data.javaTemplate || FALLBACK_TEMPLATES.java,
          python: data.pythonTemplate || FALLBACK_TEMPLATES.python,
          cpp: data.cppTemplate || FALLBACK_TEMPLATES.cpp,
          javascript: data.javascriptTemplate || FALLBACK_TEMPLATES.javascript
        };
        setTemplatesByLang(nextTemplates);
        setFullCodeByLang(nextTemplates);

        if (Array.isArray(data.sampleTestCases) && data.sampleTestCases.length > 0) {
          const formattedCases = data.sampleTestCases.map((tc, index) => ({
            id: tc.id ?? index + 1,
            name: `Case ${index + 1}`,
            input: tc.inputData ?? '',
            expectedOutput: tc.expectedOutput ?? ''
          }));
          setTestCases(formattedCases);
          setActiveCaseId(formattedCases[0].id);
        } else {
          setTestCases([{ id: 1, name: 'Case 1', input: '', expectedOutput: '' }]);
          setActiveCaseId(1);
        }

        await applyAcceptedCodeIfSolved(id, language, nextTemplates);
      } catch (err) {
        const msg = err.message || 'Failed to fetch problem.';
        setProblemError(msg);
        notify(msg, 'alert', 5000);
      } finally {
        setIsLoadingProblem(false);
      }
    };

    fetchProblem();
  }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  // Re-check accepted submission when switching language if not yet loaded for that language
  useEffect(() => {
    if (!id || isLoadingProblem) return;
    applyAcceptedCodeIfSolved(id, language, templatesByLang);
  }, [language, id, isLoadingProblem, templatesByLang, applyAcceptedCodeIfSolved]);

  useEffect(() => {
    let interval;
    if (timerRunning) {
      interval = setInterval(() => setTime(t => t + 1), 1000);
    }
    return () => clearInterval(interval);
  }, [timerRunning]);

  const formatTime = (secs) => {
    const m = Math.floor(secs / 60).toString().padStart(2, '0');
    const s = (secs % 60).toString().padStart(2, '0');
    return `${m}:${s}`;
  };

  const currentFullCode = fullCodeByLang[language] ?? '';
  const displayedCode = hideMain ? stripMainBlock(currentFullCode, language) : currentFullCode;
  const isCurrentLangSolved = solvedLangs.has(language.toLowerCase());

  const handleEditorChange = (val) => {
    const nextVal = val ?? '';

    if (hideMain && language !== 'python') {
      const placeholder = MAIN_PLACEHOLDER[language] || '// [main hidden — click "Show Main" to view]';
      const placeholderIdx = nextVal.indexOf(placeholder);
      const originalSpan = findBraceMainSpan(currentFullCode, language);

      if (placeholderIdx !== -1 && originalSpan) {
        const beforeMain = nextVal.slice(0, placeholderIdx);
        const afterMain = nextVal.slice(placeholderIdx + placeholder.length);
        const originalMainBlock = currentFullCode.slice(originalSpan.start, originalSpan.end);
        setFullCodeByLang(prev => ({
          ...prev,
          [language]: `${beforeMain}${originalMainBlock}${afterMain}`
        }));
        return;
      }
    }

    setFullCodeByLang(prev => ({ ...prev, [language]: nextVal }));
  };

  const handleResetToTemplate = () => {
    const tpl = templatesByLang[language] ?? FALLBACK_TEMPLATES[language] ?? '';
    setFullCodeByLang(prev => ({ ...prev, [language]: tpl }));
  };

  const handleAddTestCase = () => {
    const newId = testCases.length ? Math.max(...testCases.map(t => t.id)) + 1 : 1;
    setTestCases([...testCases, { id: newId, name: `Case ${newId}`, input: '', expectedOutput: '' }]);
    setActiveCaseId(newId);
  };

  const handleDeleteTestCase = (e, caseId) => {
    e.stopPropagation();
    const filtered = testCases.filter(tc => tc.id !== caseId);
    setTestCases(filtered);
    if (activeCaseId === caseId && filtered.length > 0) {
      setActiveCaseId(filtered[0].id);
    }
  };

  const handleRun = async () => {
    if (isRunning || isSubmitting) return;
    setIsRunning(true);
    setSubmitResult(null);
    setBottomPanelOpen(true);
    setActiveIoTab('output');

    try {
      const payload = {
        language,
        sourceCode: currentFullCode,
        testCases: testCases.map(tc => ({
          input: tc.input ?? '',
          expectedOutput: tc.expectedOutput ?? ''
        }))
      };

      const response = await Fetch(
        'api/execute',
        {
          method: 'POST',
          body: JSON.stringify(payload)
        },
        { allowRefresh: Boolean(getAccessToken()) }
      );

      const data = await response.json();
      if (!response.ok) {
        const msg = data.error || data.message || 'Execution request failed.';
        setRunResult({
          output: null,
          error: msg,
          caseResults: []
        });
        notify(msg, 'alert', 4500);
      } else {
        setRunResult(data);
      }
    } catch (err) {
      const msg = `Network error while running code: ${err.message}`;
      setRunResult({
        output: null,
        error: msg,
        caseResults: []
      });
      notify(msg, 'alert', 5000);
    } finally {
      setIsRunning(false);
    }
  };

  const handleSubmit = async () => {
    if (isRunning || isSubmitting || !id) return;
    setIsSubmitting(true);
    setRunResult(null);
    setBottomPanelOpen(true);
    setActiveIoTab('output');

    try {
      const payload = {
        problemId: Number(id),
        language,
        code: currentFullCode
      };

      const response = await Fetch('api/submit', {
        method: 'POST',
        body: JSON.stringify(payload)
      });

      const data = await response.json();
      if (!response.ok && !data.errorMessage) {
        const msg = data.message || 'Submission request failed.';
        setSubmitResult({
          allPassed: false,
          errorMessage: msg,
          actualOutput: '',
          expectedOutput: ''
        });
        notify(msg, 'alert', 5000);
      } else {
        setSubmitResult(data);
        if (data.allPassed) {
          setSolvedLangs(prev => new Set(prev).add(language.toLowerCase()));
          notify('Accepted! All test cases passed.', 'success', 4000);
        } else {
          notify(data.errorMessage || 'Submission did not pass all test cases.', 'warning', 4500);
        }
        await refreshStreak();
      }
    } catch (err) {
      const msg = `Network error while submitting code: ${err.message}`;
      setSubmitResult({
        allPassed: false,
        errorMessage: msg,
        actualOutput: '',
        expectedOutput: ''
      });
      notify(msg, 'alert', 5000);
    } finally {
      setIsSubmitting(false);
    }
  };

  const problemTitle = problem?.title || `Problem #${id}`;
  const isBusy = isRunning || isSubmitting;

  return (
    <div className="h-screen w-full flex flex-col bg-gray-50 dark:bg-[#0B0D14] text-gray-900 dark:text-gray-100 font-sans overflow-hidden">

      {/* Top Navbar */}
      <header className="h-14 flex items-center justify-between px-2 sm:px-4 border-b border-gray-200 dark:border-gray-800 bg-white dark:bg-[#12141C] shrink-0">
        <div className="hidden sm:flex items-center gap-2 font-semibold text-gray-700 dark:text-gray-200 truncate">
          <LayoutTemplate size={18} className="text-blue-500 shrink-0" />
          <span className="truncate">{problemTitle}</span>
          {solvedLangs.size > 0 && (
            <span className="ml-1 inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-semibold bg-emerald-100 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300 shrink-0">
              <CheckCircle2 size={12} /> Solved
            </span>
          )}
        </div>

        <div className="flex flex-1 sm:flex-none justify-start sm:justify-center items-center gap-2 sm:gap-3 ml-2 sm:ml-0">
          <div className="flex items-center bg-gray-100 dark:bg-[#1A1D24] px-3 py-1.5 rounded-md border border-gray-200 dark:border-gray-700 relative">
            <select
              value={language}
              onChange={(e) => setLanguage(e.target.value)}
              disabled={isBusy}
              className="bg-transparent appearance-none outline-none cursor-pointer pr-6 font-medium text-sm z-10 w-full"
            >
              <option value="java" className="dark:bg-gray-800">Java</option>
              <option value="python" className="dark:bg-gray-800">Python</option>
              <option value="cpp" className="dark:bg-gray-800">C++</option>
              <option value="javascript" className="dark:bg-gray-800">JavaScript</option>
            </select>
            <ChevronDown size={14} className="text-gray-500 absolute right-2 top-1/2 -translate-y-1/2 pointer-events-none" />
          </div>

          <button
            type="button"
            onClick={handleRun}
            disabled={isBusy}
            className="flex items-center gap-1 sm:gap-2 px-3 sm:px-4 py-1.5 bg-green-600 hover:bg-green-700 disabled:opacity-50 text-white rounded-md font-medium transition-colors shadow-sm text-sm"
          >
            {isRunning ? <Loader2 size={16} className="animate-spin" /> : <Play size={16} fill="currentColor" />}
            Run
          </button>

          <button
            type="button"
            onClick={handleSubmit}
            disabled={isBusy || !isAuthenticated}
            className="flex items-center gap-1 sm:gap-2 px-3 sm:px-4 py-1.5 bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white rounded-md font-medium transition-colors shadow-sm text-sm disabled:cursor-not-allowed"
            title={isAuthenticated ? 'Submit your solution' : 'Login first to submit your solution'}
          >
            {isSubmitting ? <Loader2 size={16} className="animate-spin" /> : <Send size={15} />}
            Submit
          </button>
        </div>

        <div className="flex items-center gap-2 sm:gap-3">
          <div className="font-mono text-sm sm:text-lg w-12 sm:w-16 text-right">
            {formatTime(time)}
          </div>
          <button
            type="button"
            onClick={() => setTimerRunning(!timerRunning)}
            className={`p-1.5 sm:p-2 rounded-md transition-colors ${timerRunning ? 'bg-red-100 text-red-600 dark:bg-red-900/30 dark:text-red-400' : 'bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-300'}`}
          >
            <Timer size={16} className="sm:w-4.5 sm:h-4.5" />
          </button>
          <button
            type="button"
            onClick={() => { setTime(0); setTimerRunning(false); }}
            className="hidden sm:block text-sm text-gray-500 hover:text-gray-800 dark:hover:text-white"
          >
            Reset
          </button>
        </div>
      </header>

      {/* Main Workspace with Resizable Panels */}
      <div className="flex-1 flex flex-col lg:flex-row overflow-hidden">

        {!leftPanelOpen && (
          <div
            className="w-full h-10 lg:w-10 lg:h-full shrink-0 flex flex-row lg:flex-col items-center justify-center lg:justify-start lg:py-4 border-b lg:border-b-0 lg:border-r border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-[#0B0D14] cursor-pointer hover:bg-gray-100 dark:hover:bg-[#1A1D24]"
            onClick={() => setLeftPanelOpen(true)}
          >
            <ChevronDown size={16} className="block lg:hidden text-gray-500 mr-2" />
            <span className="block lg:hidden text-sm font-medium text-gray-600 dark:text-gray-300">Show Description</span>

            <ChevronRight size={16} className="hidden lg:block text-gray-500 mb-4" />
            <span className="hidden lg:block writing-vertical text-sm text-gray-500 tracking-widest font-medium" style={{ writingMode: 'vertical-rl' }}>Description</span>
          </div>
        )}

        <Group orientation={isMobile ? 'vertical' : 'horizontal'} className="flex-1">

          {/* Left Panel - Problem Description */}
          {leftPanelOpen && (
            <>
              <Panel defaultSize="50%" minSize={20}>
                <div className="h-full flex flex-col bg-white dark:bg-[#12141C]">
                  <div className="h-10 shrink-0 flex items-center justify-between px-4 border-b border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-[#0B0D14]">
                    <span className="font-medium text-sm">Description</span>
                    <button type="button" onClick={() => setLeftPanelOpen(false)} className="text-gray-500 hover:text-gray-800 dark:hover:text-white">
                      <ChevronLeft size={16} className="hidden lg:block" />
                      <ChevronUp size={16} className="block lg:hidden" />
                    </button>
                  </div>

                  <div className="flex-1 p-4 sm:p-6 overflow-y-auto min-h-0">
                    {isLoadingProblem ? (
                      <div className="flex items-center justify-center py-12 text-gray-500">
                        <Loader2 className="animate-spin mr-2 text-blue-500" size={20} />
                        <span>Loading problem...</span>
                      </div>
                    ) : problemError ? (
                      <div className="text-red-500 text-sm">{problemError}</div>
                    ) : (
                      <>
                        <div className="flex items-center gap-3 mb-4">
                          <h2 className="text-lg sm:text-xl font-bold text-gray-900 dark:text-white">
                            {problem.id}. {problem.title}
                          </h2>
                          {problem.difficulty && (
                            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-100 text-blue-700 dark:bg-blue-900/30 dark:text-blue-300">
                              {problem.difficulty}
                            </span>
                          )}
                        </div>

                        <div className="prose dark:prose-invert max-w-none text-sm sm:text-base text-gray-700 dark:text-gray-300 [&_pre]:bg-gray-100 [&_pre]:dark:bg-[#0B0D14] [&_pre]:p-3 [&_pre]:rounded-md [&_pre]:border [&_pre]:border-gray-200 [&_pre]:dark:border-gray-800 [&_code]:font-mono [&_code]:text-xs sm:[&_code]:text-sm">
                          <ReactMarkdown remarkPlugins={[remarkGfm]}>
                            {problem.description || ''}
                          </ReactMarkdown>
                        </div>

                        {problem.constraints && (
                          <div className="mt-6 pt-4 border-t border-gray-200 dark:border-gray-800">
                            <h3 className="text-sm font-semibold text-gray-800 dark:text-gray-200 mb-2">Constraints</h3>
                            <div className="prose dark:prose-invert max-w-none p-3 rounded-md bg-gray-50 dark:bg-[#0B0D14] border border-gray-200 dark:border-gray-800 text-xs sm:text-sm text-gray-700 dark:text-gray-300">
                              <ReactMarkdown remarkPlugins={[remarkGfm]}>
                                {problem.constraints}
                              </ReactMarkdown>
                            </div>
                          </div>
                        )}
                      </>
                    )}
                  </div>
                </div>
              </Panel>

              <Separator className={`bg-gray-200 dark:bg-gray-800 hover:bg-blue-500 dark:hover:bg-blue-500 transition-colors flex items-center justify-center z-10 ${isMobile ? 'h-2 cursor-row-resize' : 'w-2 cursor-col-resize'}`}>
                <div className={`bg-gray-400 dark:bg-gray-600 rounded-full ${isMobile ? 'w-8 h-1' : 'h-8 w-1'}`} />
              </Separator>
            </>
          )}

          {/* Right Area (Editor + I/O) */}
          <Panel minSize={30}>
            <Group orientation="vertical">

              {/* Editor Panel */}
              <Panel defaultSize={bottomPanelOpen ? 60 : 100} minSize={20}>
                <div className="h-full flex flex-col bg-white dark:bg-[#12141C] relative">
                  <div className="h-10 shrink-0 flex items-center justify-between px-4 border-b border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-[#0B0D14]">
                    <div className="flex items-center gap-2">
                      <span className="font-medium text-sm text-gray-600 dark:text-gray-300">Code Editor</span>
                      {isCurrentLangSolved && (
                        <span className="text-[11px] px-2 py-0.5 rounded bg-emerald-100 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300 font-medium">
                          Loaded Accepted Code
                        </span>
                      )}
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={handleResetToTemplate}
                        className="flex items-center gap-1 text-xs px-2.5 py-1 rounded bg-gray-200/80 dark:bg-[#1A1D24] hover:bg-gray-300 dark:hover:bg-gray-700 text-gray-700 dark:text-gray-200 transition-colors"
                        title="Reset editor to starter template"
                      >
                        <RotateCcw size={12} />
                        Template
                      </button>
                      <button
                        type="button"
                        onClick={() => setHideMain(prev => !prev)}
                        className="flex items-center gap-1.5 text-xs px-2.5 py-1 rounded bg-gray-200/80 dark:bg-[#1A1D24] hover:bg-gray-300 dark:hover:bg-gray-700 text-gray-700 dark:text-gray-200 transition-colors"
                        title="Toggle visibility of main method / entry wrapper"
                      >
                        {hideMain ? <Eye size={13} /> : <EyeOff size={13} />}
                        {hideMain ? 'Show Main' : 'Hide Main'}
                      </button>
                    </div>
                  </div>
                  <div className="flex-1 relative min-h-0">
                    <Editor
                      height="100%"
                      language={language === 'cpp' ? 'cpp' : language}
                      theme={isDark ? 'vs-dark' : 'light'}
                      value={displayedCode}
                      onChange={handleEditorChange}
                      options={{ minimap: { enabled: false }, fontSize: isMobile ? 12 : 14 }}
                    />
                  </div>
                </div>
              </Panel>

              {bottomPanelOpen && (
                <Separator className="h-2 bg-gray-200 dark:bg-gray-800 hover:bg-blue-500 dark:hover:bg-blue-500 transition-colors flex items-center justify-center cursor-row-resize z-10">
                  <div className="w-8 h-1 bg-gray-400 dark:bg-gray-600 rounded-full" />
                </Separator>
              )}

              {/* I/O Bottom Panel */}
              {bottomPanelOpen ? (
                <Panel defaultSize={40} minSize={15}>
                  <div className="h-full flex flex-col bg-white dark:bg-[#12141C]">
                    <div className="h-10 shrink-0 flex items-center justify-between px-2 sm:px-4 border-b border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-[#0B0D14]">
                      <div className="flex gap-2 sm:gap-4 h-full">
                        <button
                          type="button"
                          onClick={() => setActiveIoTab('input')}
                          className={`h-full px-2 text-xs sm:text-sm font-medium border-b-2 transition-colors ${activeIoTab === 'input' ? 'border-blue-500 text-blue-600 dark:text-blue-400' : 'border-transparent text-gray-500 hover:text-gray-800 dark:hover:text-gray-200'}`}
                        >
                          Test Cases
                        </button>
                        <button
                          type="button"
                          onClick={() => setActiveIoTab('output')}
                          className={`h-full px-2 text-xs sm:text-sm font-medium border-b-2 transition-colors ${activeIoTab === 'output' ? 'border-blue-500 text-blue-600 dark:text-blue-400' : 'border-transparent text-gray-500 hover:text-gray-800 dark:hover:text-gray-200'}`}
                        >
                          Execution Output
                        </button>
                      </div>
                      <button type="button" onClick={() => setBottomPanelOpen(false)} className="text-gray-500 hover:text-gray-800 dark:hover:text-white p-2">
                        <ChevronDown size={16} />
                      </button>
                    </div>

                    <div className="flex-1 flex overflow-hidden min-h-0">
                      {activeIoTab === 'input' ? (
                        <div className="flex-1 flex flex-col p-2 sm:p-4 min-w-0">
                          <div className="flex gap-2 mb-2 sm:mb-4 overflow-x-auto pb-2 shrink-0">
                            {testCases.map((tc) => (
                              <div
                                key={tc.id}
                                onClick={() => setActiveCaseId(tc.id)}
                                className={`flex items-center gap-2 px-3 py-1.5 rounded-md cursor-pointer text-sm font-medium transition-colors shrink-0 ${activeCaseId === tc.id ? 'bg-gray-200 text-gray-900 dark:bg-[#1A1D24] dark:text-white' : 'bg-gray-100 text-gray-600 dark:bg-gray-800/50 dark:text-gray-400 hover:bg-gray-200 dark:hover:bg-gray-800'}`}
                              >
                                {tc.name}
                                {testCases.length > 1 && (
                                  <Trash2 size={14} className="opacity-50 hover:opacity-100 text-red-500" onClick={(e) => handleDeleteTestCase(e, tc.id)} />
                                )}
                              </div>
                            ))}
                            <button type="button" onClick={handleAddTestCase} className="flex items-center gap-1 px-3 py-1.5 rounded-md bg-gray-100 text-gray-600 dark:bg-gray-800/50 dark:text-gray-400 hover:bg-gray-200 dark:hover:bg-gray-800 text-sm font-medium transition-colors shrink-0">
                              <Plus size={14} /> New Case
                            </button>
                          </div>

                          <div className="flex-1 flex flex-col min-h-0">
                            <p className="text-xs text-gray-500 mb-1 sm:mb-2 shrink-0">Standard Input (supports spaces, multi-line &amp; matrices)</p>
                            <textarea
                              className="w-full flex-1 p-2 sm:p-3 resize-none rounded-md bg-gray-50 dark:bg-[#0B0D14] border border-gray-200 dark:border-gray-800 focus:outline-none focus:ring-1 focus:ring-blue-500 font-mono text-sm text-gray-800 dark:text-gray-300"
                              value={activeTestCase?.input || ''}
                              onChange={(e) => {
                                const updated = testCases.map(t => t.id === activeCaseId ? { ...t, input: e.target.value } : t);
                                setTestCases(updated);
                              }}
                              placeholder="Enter test case inputs here..."
                            />
                          </div>
                        </div>
                      ) : (
                        <div className="flex-1 p-4 font-mono text-sm overflow-y-auto space-y-3">
                          {isRunning || isSubmitting ? (
                            <div className="flex items-center gap-2 text-gray-500">
                              <Loader2 size={18} className="animate-spin text-blue-500" />
                              <span>{isSubmitting ? 'Evaluating against all test cases in Docker...' : 'Running against visible test cases in Docker...'}</span>
                            </div>
                          ) : submitResult ? (
                            submitResult.allPassed ? (
                              <div className="p-3 rounded-md bg-green-50 dark:bg-green-950/30 border border-green-200 dark:border-green-800 text-green-700 dark:text-green-300 flex items-center gap-2">
                                <CheckCircle2 size={18} className="shrink-0" />
                                <span>Accepted — All test cases passed!</span>
                              </div>
                            ) : (
                              <div className="p-3 rounded-md bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-800 text-red-700 dark:text-red-300 space-y-2">
                                <div className="flex items-center gap-2 font-semibold">
                                  <XCircle size={18} className="shrink-0" />
                                  <span>{submitResult.errorMessage || 'Submission Failed'}</span>
                                </div>
                                {submitResult.actualOutput !== undefined && submitResult.actualOutput !== '' && (
                                  <div>
                                    <div className="text-xs opacity-75">Actual Output:</div>
                                    <pre className="whitespace-pre-wrap text-xs mt-0.5">{submitResult.actualOutput}</pre>
                                  </div>
                                )}
                                {submitResult.expectedOutput !== undefined && submitResult.expectedOutput !== '' && (
                                  <div>
                                    <div className="text-xs opacity-75">Expected Output:</div>
                                    <pre className="whitespace-pre-wrap text-xs mt-0.5">{submitResult.expectedOutput}</pre>
                                  </div>
                                )}
                              </div>
                            )
                          ) : runResult ? (
                            runResult.error ? (
                              <pre className="p-3 rounded-md bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-800 text-red-600 dark:text-red-400 whitespace-pre-wrap text-xs">
                                {runResult.error}
                              </pre>
                            ) : Array.isArray(runResult.caseResults) && runResult.caseResults.length > 0 ? (
                              <div className="space-y-2">
                                {runResult.caseResults.map((res) => (
                                  <div
                                    key={res.caseNumber}
                                    className="p-2.5 rounded-md bg-gray-50 dark:bg-[#0B0D14] border border-gray-200 dark:border-gray-800 text-xs space-y-1"
                                  >
                                    <div className="flex items-center justify-between font-semibold">
                                      <span>Case {res.caseNumber}</span>
                                      <span className={res.passed ? 'text-green-600 dark:text-green-400' : 'text-yellow-600 dark:text-yellow-400'}>
                                        {res.error ? 'Error' : res.expectedOutput ? (res.passed ? 'Passed' : 'Mismatch') : 'Executed'}
                                      </span>
                                    </div>
                                    {res.error && <div className="text-red-500 whitespace-pre-wrap">{res.error}</div>}
                                    <div>
                                      <span className="text-gray-500">Output: </span>
                                      <pre className="inline whitespace-pre-wrap text-gray-800 dark:text-gray-200">{res.actualOutput || '(empty)'}</pre>
                                    </div>
                                  </div>
                                ))}
                              </div>
                            ) : (
                              <pre className="whitespace-pre-wrap text-gray-800 dark:text-gray-200 text-xs">
                                {runResult.output || 'No output.'}
                              </pre>
                            )
                          ) : (
                            <div className="text-gray-500">
                              <p className="mb-2">Ready to run.</p>
                              <p className="text-xs opacity-60">Click &apos;Run&apos; for visible test cases or &apos;Submit&apos; for full evaluation.</p>
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                </Panel>
              ) : (
                <div className="h-10 shrink-0 flex items-center justify-between px-2 sm:px-4 border-t border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-[#0B0D14]">
                  <span className="text-sm font-medium text-gray-600 dark:text-gray-300">Terminal</span>
                  <button type="button" onClick={() => setBottomPanelOpen(true)} className="text-gray-500 hover:text-gray-800 dark:hover:text-white p-2">
                    <ChevronUp size={16} />
                  </button>
                </div>
              )}

            </Group>
          </Panel>
        </Group>
      </div>
    </div>
  );
};

export default ProblemWorkspace;