import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import MDEditor from '@uiw/react-md-editor';
import Editor from '@monaco-editor/react';
import TopLoadingBar from '../components/shared/TopLoadingBar';
import { ArrowLeft, Save, CheckCircle2, XCircle, Plus, Trash2, Code2 } from 'lucide-react';
import { useNotification } from '../components/shared/NotificationProvider';

const BACKEND_BASE_URL = import.meta.env.VITE_BACKEND_BASE_URL || 'http://localhost:8080/';

const DEFAULT_TEMPLATES = {
  javaTemplate: `import java.util.*;\n\npublic class Solution {\n    // Write your solution method here\n\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // Read input and call solution method\n    }\n}`,
  pythonTemplate: `import sys\n\n# Write your solution function here\n\ndef main():\n    data = sys.stdin.read().splitlines()\n    # Parse input and call solution function\n\nif __name__ == "__main__":\n    main()`,
  cppTemplate: `#include <bits/stdc++.h>\nusing namespace std;\n\n// Write your solution function here\n\nint main() {\n    ios::sync_with_stdio(false);\n    cin.tie(nullptr);\n    // Read input and call solution function\n    return 0;\n}`,
  javascriptTemplate: `const fs = require('fs');\n\n// Write your solution function here\n\nfunction main() {\n    const input = fs.readFileSync(0, 'utf8').trim();\n    // Parse input and call solution function\n}\n\nmain();`
};

const AdminProposalReview = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [isLoading, setIsLoading] = useState(true);
  const [isProcessing, setIsProcessing] = useState(false);
  const [isDark, setIsDark] = useState(document.documentElement.classList.contains('dark'));
  const [activeTemplateTab, setActiveTemplateTab] = useState('javaTemplate');
  const { notify } = useNotification();

  const [proposal, setProposal] = useState({
    title: '',
    difficulty: 'EASY',
    descriptionMarkdown: '',
    constraints: '',
    solutionLanguage: 'java',
    solutionCode: '',
    javaTemplate: DEFAULT_TEMPLATES.javaTemplate,
    pythonTemplate: DEFAULT_TEMPLATES.pythonTemplate,
    cppTemplate: DEFAULT_TEMPLATES.cppTemplate,
    javascriptTemplate: DEFAULT_TEMPLATES.javascriptTemplate,
    testCases: []
  });

  useEffect(() => {
    const observer = new MutationObserver(() => setIsDark(document.documentElement.classList.contains('dark')));
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] });
    return () => observer.disconnect();
  }, []);

  const getBaseUrl = () =>
    BACKEND_BASE_URL.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL}/`;

  const extractErrorMessage = async (response, fallback) => {
    try {
      const contentType = response.headers.get('content-type') || '';
      if (contentType.includes('application/json')) {
        const data = await response.json();
        return data.message || data.error || fallback;
      }
      const text = await response.text();
      return text || fallback;
    } catch {
      return fallback;
    }
  };

  useEffect(() => {
    const fetchProposal = async () => {
      const token = localStorage.getItem('token');
      try {
        const response = await fetch(`${getBaseUrl()}api/admin/proposals/${id}`, {
          headers: { 'Authorization': `Bearer ${token}` }
        });
        if (response.ok) {
          const data = await response.json();
          const normalizedCases = (data.testCases || []).map(tc => ({
            ...tc,
            isSample: Boolean(tc.isSample ?? tc.sample ?? false)
          }));

          setProposal({
            ...data,
            constraints: data.constraints || '',
            solutionLanguage: data.solutionLanguage || 'java',
            solutionCode: data.solutionCode || '',
            javaTemplate: data.javaTemplate || DEFAULT_TEMPLATES.javaTemplate,
            pythonTemplate: data.pythonTemplate || DEFAULT_TEMPLATES.pythonTemplate,
            cppTemplate: data.cppTemplate || DEFAULT_TEMPLATES.cppTemplate,
            javascriptTemplate: data.javascriptTemplate || DEFAULT_TEMPLATES.javascriptTemplate,
            testCases: normalizedCases
          });
        } else {
          const msg = await extractErrorMessage(response, 'Failed to load proposal details.');
          notify(msg, 'alert', 5000);
          navigate('/admin');
        }
      } catch (error) {
        console.error('Error fetching proposal:', error);
        notify('Network error while loading proposal details.', 'alert', 5000);
      } finally {
        setIsLoading(false);
      }
    };
    fetchProposal();
  }, [id, navigate, notify]);

  const buildPayload = () => ({
    title: proposal.title,
    difficulty: proposal.difficulty,
    descriptionMarkdown: proposal.descriptionMarkdown,
    constraints: proposal.constraints,
    solutionLanguage: proposal.solutionLanguage,
    solutionCode: proposal.solutionCode,
    javaTemplate: proposal.javaTemplate,
    pythonTemplate: proposal.pythonTemplate,
    cppTemplate: proposal.cppTemplate,
    javascriptTemplate: proposal.javascriptTemplate,
    testCases: (proposal.testCases || []).map(tc => ({
      inputData: tc.inputData,
      expectedOutput: tc.expectedOutput,
      isSample: Boolean(tc.isSample ?? tc.sample ?? false)
    }))
  });

  const handleUpdateDB = async () => {
    setIsProcessing(true);
    const token = localStorage.getItem('token');
    try {
      const response = await fetch(`${getBaseUrl()}api/admin/proposals/${id}`, {
        method: 'PUT',
        headers: {
          'Authorization': `Bearer ${token}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(buildPayload())
      });
      if (response.ok) {
        notify('Proposal & language templates updated in database successfully.', 'success', 4000);
      } else {
        const msg = await extractErrorMessage(response, 'Failed to update proposal.');
        notify(msg, 'alert', 5500);
      }
    } catch (error) {
      console.error('Error updating proposal:', error);
      notify('Network error while updating proposal.', 'alert', 5000);
    } finally {
      setIsProcessing(false);
    }
  };

  const handleApproveProposal = async () => {
    setIsProcessing(true);
    const token = localStorage.getItem('token');
    try {
      const response = await fetch(`${getBaseUrl()}api/admin/proposals/${id}/approve`, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(buildPayload())
      });
      if (response.ok) {
        notify('Proposal & language templates approved and published to problems.', 'success', 4000);
        navigate('/admin');
      } else {
        const msg = await extractErrorMessage(response, 'Failed to approve proposal.');
        notify(msg, 'alert', 5500);
      }
    } catch (error) {
      console.error('Error approving proposal:', error);
      notify('Network error while approving proposal.', 'alert', 5000);
    } finally {
      setIsProcessing(false);
    }
  };

  const handleRejectProposal = async () => {
    setIsProcessing(true);
    const token = localStorage.getItem('token');
    try {
      const response = await fetch(`${getBaseUrl()}api/admin/proposals/${id}/reject`, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({ feedback: 'Does not meet platform guidelines.' })
      });
      if (response.ok) {
        notify('Proposal rejected.', 'info', 4000);
        navigate('/admin');
      } else {
        const msg = await extractErrorMessage(response, 'Failed to reject proposal.');
        notify(msg, 'alert', 5500);
      }
    } catch (error) {
      console.error('Error rejecting proposal:', error);
      notify('Network error while rejecting proposal.', 'alert', 5000);
    } finally {
      setIsProcessing(false);
    }
  };

  const handleDeleteProposal = async () => {
    const confirmed = window.confirm('Are you sure you want to permanently delete this proposal?');
    if (!confirmed) return;

    setIsProcessing(true);
    const token = localStorage.getItem('token');
    try {
      const response = await fetch(`${getBaseUrl()}api/admin/proposals/${id}`, {
        method: 'DELETE',
        headers: {
          'Authorization': `Bearer ${token}`
        }
      });
      if (response.ok) {
        notify('Proposal deleted successfully.', 'success', 4000);
        navigate('/admin');
      } else {
        const msg = await extractErrorMessage(response, 'Failed to delete proposal.');
        notify(msg, 'alert', 6000);
      }
    } catch (error) {
      console.error('Error deleting proposal:', error);
      notify('Network error while deleting proposal.', 'alert', 5000);
    } finally {
      setIsProcessing(false);
    }
  };

  const handleTestCaseChange = (index, field, value) => {
    const updatedTestCases = [...proposal.testCases];
    updatedTestCases[index] = { ...updatedTestCases[index], [field]: value };
    setProposal({ ...proposal, testCases: updatedTestCases });
  };

  const templateTabs = [
    { key: 'javaTemplate', label: 'Java', monacoLang: 'java' },
    { key: 'pythonTemplate', label: 'Python', monacoLang: 'python' },
    { key: 'cppTemplate', label: 'C++', monacoLang: 'cpp' },
    { key: 'javascriptTemplate', label: 'JavaScript', monacoLang: 'javascript' }
  ];

  const currentTabMeta = templateTabs.find(t => t.key === activeTemplateTab) || templateTabs[0];

  if (isLoading) {
    return <TopLoadingBar />;
  }

  return (
    <div className="min-h-screen bg-gray-50 dark:bg-[#0B0D14] text-gray-900 dark:text-gray-100 p-8">
      <div className="max-w-5xl mx-auto space-y-6">

        {/* Header & Back Button */}
        <div className="flex items-center justify-between mb-8">
          <div className="flex items-center gap-4">
            <button onClick={() => navigate('/admin')} className="p-2 hover:bg-gray-200 dark:hover:bg-gray-800 rounded-full transition-colors">
              <ArrowLeft size={24} />
            </button>
            <h1 className="text-3xl font-bold">Review Proposal</h1>
          </div>

          <div className="flex gap-3">
            <button
              type="button"
              onClick={handleDeleteProposal}
              disabled={isProcessing}
              className="flex items-center gap-2 px-4 py-2 bg-red-600 hover:bg-red-700 text-white rounded-lg font-medium disabled:opacity-50 transition-colors"
            >
              <Trash2 size={18} /> Delete
            </button>
            <button
              type="button"
              onClick={handleUpdateDB}
              disabled={isProcessing}
              className="flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-lg font-medium disabled:opacity-50 transition-colors"
            >
              <Save size={18} /> Update &amp; Save
            </button>
          </div>
        </div>

        <div className="space-y-6">

          {/* Title & Difficulty */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium mb-1.5">Problem Title</label>
                <input
                  type="text"
                  value={proposal.title}
                  onChange={(e) => setProposal({ ...proposal, title: e.target.value })}
                  className="w-full px-4 py-2 bg-gray-50 dark:bg-[#1A1D24] border border-gray-300 dark:border-gray-700 rounded-lg outline-none"
                />
              </div>
              <div>
                <label className="block text-sm font-medium mb-1.5">Difficulty</label>
                <select
                  value={proposal.difficulty}
                  onChange={(e) => setProposal({ ...proposal, difficulty: e.target.value })}
                  className="w-full px-4 py-2 bg-gray-50 dark:bg-[#1A1D24] border border-gray-300 dark:border-gray-700 rounded-lg outline-none"
                >
                  <option value="EASY">Easy</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HARD">Hard</option>
                </select>
              </div>
            </div>
          </div>

          {/* Description Markdown */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <label className="block text-sm font-medium">Description</label>
            <div data-color-mode="light" className="dark:hidden">
              <MDEditor value={proposal.descriptionMarkdown} onChange={(val) => setProposal({ ...proposal, descriptionMarkdown: val || '' })} height={300} />
            </div>
            <div data-color-mode="dark" className="hidden dark:block">
              <MDEditor value={proposal.descriptionMarkdown} onChange={(val) => setProposal({ ...proposal, descriptionMarkdown: val || '' })} height={300} style={{ backgroundColor: '#1A1D24' }} />
            </div>
          </div>

          {/* Constraints */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <label className="block text-sm font-medium">Constraints</label>
            <textarea
              rows={3}
              value={proposal.constraints}
              onChange={(e) => setProposal({ ...proposal, constraints: e.target.value })}
              className="w-full p-3 bg-gray-50 dark:bg-[#1A1D24] border border-gray-300 dark:border-gray-700 rounded-lg font-mono text-sm outline-none"
            />
          </div>

          {/* Admin Starter Templates for Supported Languages */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Code2 size={18} className="text-blue-500" />
                <div>
                  <h3 className="text-lg font-semibold">Starter Templates for Solvers (No Solution Body)</h3>
                  <p className="text-xs text-gray-500">
                    Write clean templates for each language with <code>main</code> reading input and calling the solution method—users will see these without the reference solution.
                  </p>
                </div>
              </div>

              <div className="flex gap-1.5 bg-gray-100 dark:bg-[#1A1D24] p-1 rounded-lg border border-gray-200 dark:border-gray-700">
                {templateTabs.map(tab => (
                  <button
                    key={tab.key}
                    type="button"
                    onClick={() => setActiveTemplateTab(tab.key)}
                    className={`px-3 py-1 rounded-md text-xs font-medium transition-colors ${activeTemplateTab === tab.key
                      ? 'bg-blue-600 text-white'
                      : 'text-gray-600 dark:text-gray-300 hover:bg-gray-200 dark:hover:bg-gray-800'
                      }`}
                  >
                    {tab.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="border border-gray-200 dark:border-gray-800 rounded-lg overflow-hidden">
              <Editor
                height="280px"
                language={currentTabMeta.monacoLang}
                value={proposal[activeTemplateTab] || ''}
                onChange={(val) => setProposal({ ...proposal, [activeTemplateTab]: val || '' })}
                theme={isDark ? 'vs-dark' : 'light'}
                options={{ minimap: { enabled: false }, fontSize: 14 }}
              />
            </div>
          </div>

          {/* Proposer Reference Solution Editor */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <div className="flex justify-between items-center">
              <div>
                <label className="block text-sm font-medium">Proposer Reference Solution (Internal / Verification)</label>
                <p className="text-xs text-gray-500">Kept private from solvers; used for reference and verification.</p>
              </div>
              <select
                value={proposal.solutionLanguage}
                onChange={(e) => setProposal({ ...proposal, solutionLanguage: e.target.value })}
                className="p-2 bg-gray-50 dark:bg-[#1A1D24] border border-gray-300 dark:border-gray-700 rounded-lg text-sm"
              >
                <option value="java">Java</option>
                <option value="cpp">C++</option>
                <option value="python">Python</option>
                <option value="javascript">JavaScript</option>
              </select>
            </div>
            <div className="border border-gray-200 dark:border-gray-800 rounded-lg overflow-hidden">
              <Editor
                height="300px"
                language={proposal.solutionLanguage === 'cpp' ? 'cpp' : proposal.solutionLanguage}
                value={proposal.solutionCode}
                onChange={(val) => setProposal({ ...proposal, solutionCode: val || '' })}
                theme={isDark ? 'vs-dark' : 'light'}
                options={{ minimap: { enabled: false } }}
              />
            </div>
          </div>

          {/* Test Cases */}
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 space-y-4">
            <div className="flex justify-between items-center">
              <h3 className="font-semibold text-lg">Test Cases</h3>
              <button
                type="button"
                onClick={() => setProposal({ ...proposal, testCases: [...proposal.testCases, { inputData: '', expectedOutput: '', isSample: false }] })}
                className="flex items-center gap-1 text-sm text-blue-600 hover:underline"
              >
                <Plus size={16} /> Add Test Case
              </button>
            </div>

            {proposal.testCases.map((tc, idx) => (
              <div key={idx} className="p-4 border border-gray-200 dark:border-gray-700 rounded-lg bg-gray-50 dark:bg-[#1A1D24] relative">
                <div className="flex justify-between items-center mb-2">
                  <span className="text-sm font-bold text-gray-500">Test Case {idx + 1}</span>
                  <button
                    type="button"
                    onClick={() => setProposal({ ...proposal, testCases: proposal.testCases.filter((_, i) => i !== idx) })}
                    className="text-red-500 hover:text-red-700"
                  ><Trash2 size={16} /></button>
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-medium mb-1">Input</label>
                    <textarea
                      value={tc.inputData}
                      onChange={(e) => handleTestCaseChange(idx, 'inputData', e.target.value)}
                      className="w-full p-2 text-sm font-mono bg-white dark:bg-[#0B0D14] border border-gray-300 dark:border-gray-700 rounded outline-none"
                      rows="3"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium mb-1">Expected Output</label>
                    <textarea
                      value={tc.expectedOutput}
                      onChange={(e) => handleTestCaseChange(idx, 'expectedOutput', e.target.value)}
                      className="w-full p-2 text-sm font-mono bg-white dark:bg-[#0B0D14] border border-gray-300 dark:border-gray-700 rounded outline-none"
                      rows="3"
                    />
                  </div>
                </div>
                <label className="flex items-center gap-2 mt-3 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(tc.isSample)}
                    onChange={(e) => handleTestCaseChange(idx, 'isSample', e.target.checked)}
                    className="rounded text-blue-600"
                  />
                  <span className="text-sm">Mark as Sample (Visible to users)</span>
                </label>
              </div>
            ))}
          </div>

          {/* Action Footer */}
          <div className="flex justify-end gap-4 pt-4 pb-12">
            <button
              type="button"
              disabled={isProcessing}
              onClick={handleRejectProposal}
              className="flex items-center gap-2 px-6 py-3 text-red-600 bg-red-50 dark:bg-red-900/20 hover:bg-red-100 rounded-xl font-bold transition-colors disabled:opacity-50"
            >
              <XCircle size={20} /> Reject Proposal
            </button>
            <button
              type="button"
              disabled={isProcessing}
              onClick={handleApproveProposal}
              className="flex items-center gap-2 px-6 py-3 text-white bg-green-600 hover:bg-green-700 rounded-xl font-bold transition-colors shadow-lg disabled:opacity-50"
            >
              <CheckCircle2 size={20} />
              Approve &amp; Publish to Problems
            </button>
          </div>

        </div>
      </div>
    </div>
  );
};

export default AdminProposalReview;