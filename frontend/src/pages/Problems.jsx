import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Search,
  Filter,
  ChevronLeft,
  ChevronRight,
  Circle,
  CheckCircle2,
  Loader2
} from 'lucide-react';

const BACKEND_BASE_URL = import.meta.env.VITE_BACKEND_BASE_URL;
const ITEMS_PER_PAGE = 10;

const getBaseUrl = () =>
  BACKEND_BASE_URL?.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL || 'http://localhost:8080'}/`;

const Problems = () => {
  const navigate = useNavigate();

  const [problems, setProblems] = useState([]);
  const [solvedIds, setSolvedIds] = useState(() => new Set());
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [currentPage, setCurrentPage] = useState(1);
  const [searchTerm, setSearchTerm] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [selectedDifficulty, setSelectedDifficulty] = useState('ALL');
  const [isFilterOpen, setIsFilterOpen] = useState(false);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchTerm);
      setCurrentPage(1);
    }, 300);

    return () => clearTimeout(timer);
  }, [searchTerm]);

  // Fetch solved problem IDs once per mount/auth token into a Set for O(1) lookup
  useEffect(() => {
    const fetchSolvedIds = async () => {
      const token = localStorage.getItem('token');
      if (!token) {
        setSolvedIds(new Set());
        return;
      }

      try {
        const res = await fetch(`${getBaseUrl()}api/problems/solved-ids`, {
          headers: { Authorization: `Bearer ${token}` }
        });
        if (res.ok) {
          const data = await res.json();
          const list = Array.isArray(data.solvedProblemIds) ? data.solvedProblemIds : [];
          setSolvedIds(new Set(list.map(Number)));
        }
      } catch (error) {
        console.error('Failed to fetch solved problem IDs:', error);
      }
    };

    fetchSolvedIds();
  }, []);

  useEffect(() => {
    const fetchProblems = async () => {
      setIsLoading(true);
      const token = localStorage.getItem('token');
      try {
        let url = `${getBaseUrl()}api/problems?page=${currentPage}&size=${ITEMS_PER_PAGE}`;
        if (debouncedSearch.trim()) {
          url += `&search=${encodeURIComponent(debouncedSearch.trim())}`;
        }
        if (selectedDifficulty !== 'ALL') {
          url += `&difficulty=${encodeURIComponent(selectedDifficulty)}`;
        }

        const response = await fetch(url, {
          headers: token ? { Authorization: `Bearer ${token}` } : {}
        });

        if (response.ok) {
          const data = await response.json();
          setProblems(data.content || []);
          setTotalPages(data.totalPages || 1);
          setTotalElements(data.totalElements || 0);
        } else {
          console.error('Failed to fetch problems');
        }
      } catch (error) {
        console.error('Error connecting to problems API', error);
      } finally {
        setIsLoading(false);
      }
    };

    fetchProblems();
  }, [currentPage, debouncedSearch, selectedDifficulty]);

  const getDifficultyColor = (difficulty) => {
    const diff = difficulty?.toUpperCase();
    switch (diff) {
      case 'EASY':
        return 'text-green-600 bg-green-100 dark:bg-green-900/20 dark:text-green-400';
      case 'MEDIUM':
        return 'text-yellow-600 bg-yellow-100 dark:bg-yellow-900/20 dark:text-yellow-400';
      case 'HARD':
        return 'text-red-600 bg-red-100 dark:bg-red-900/20 dark:text-red-400';
      default:
        return 'text-gray-600 bg-gray-100 dark:bg-gray-800 dark:text-gray-400';
    }
  };

  const handleRowClick = (problemId) => {
    navigate(`/problem/${problemId}`);
  };

  const startIndex = (currentPage - 1) * ITEMS_PER_PAGE;

  return (
    <div className="min-h-screen bg-gray-50 dark:bg-[#0B0D14] text-gray-900 dark:text-gray-100 font-sans transition-colors duration-200 py-8">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold tracking-tight mb-2">Problem Directory</h1>
          <p className="text-gray-600 dark:text-gray-400">
            Master algorithms from top tech companies and prepare for your next interview.
          </p>
        </div>

        <div className="flex flex-col sm:flex-row justify-between gap-4 mb-6 relative">
          <div className="relative w-full sm:w-96">
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
              <Search size={18} className="text-gray-400" />
            </div>
            <input
              type="text"
              placeholder="Search problems by title..."
              className="w-full pl-10 pr-4 py-2 bg-white dark:bg-[#12141C] border border-gray-200 dark:border-gray-800 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500 text-sm transition-shadow shadow-sm"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
            />
          </div>

          <div className="relative">
            <button
              type="button"
              onClick={() => setIsFilterOpen(!isFilterOpen)}
              className="flex items-center justify-center gap-2 px-4 py-2 bg-white dark:bg-[#12141C] border border-gray-200 dark:border-gray-800 rounded-lg hover:bg-gray-50 dark:hover:bg-[#1A1D24] transition-colors text-sm font-medium shadow-sm w-full sm:w-auto"
            >
              <Filter size={16} />
              {selectedDifficulty === 'ALL'
                ? 'Difficulty: All'
                : `Difficulty: ${selectedDifficulty.charAt(0) + selectedDifficulty.slice(1).toLowerCase()}`}
            </button>

            {isFilterOpen && (
              <div className="absolute right-0 mt-2 w-48 bg-white dark:bg-[#12141C] border border-gray-200 dark:border-gray-800 rounded-lg shadow-lg z-20 py-1">
                {['ALL', 'EASY', 'MEDIUM', 'HARD'].map((diff) => (
                  <button
                    type="button"
                    key={diff}
                    onClick={() => {
                      setSelectedDifficulty(diff);
                      setIsFilterOpen(false);
                      setCurrentPage(1);
                    }}
                    className={`w-full text-left px-4 py-2 text-sm hover:bg-gray-100 dark:hover:bg-[#1A1D24] transition-colors ${
                      selectedDifficulty === diff
                        ? 'font-semibold text-blue-600 dark:text-blue-400'
                        : 'text-gray-700 dark:text-gray-300'
                    }`}
                  >
                    {diff === 'ALL'
                      ? 'All Difficulties'
                      : diff.charAt(0) + diff.slice(1).toLowerCase()}
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="bg-white dark:bg-[#12141C] border border-gray-200 dark:border-gray-800 rounded-xl shadow-sm overflow-hidden mb-6 relative min-h-75">
          {isLoading && (
            <div className="absolute inset-0 flex justify-center items-center bg-white/50 dark:bg-[#12141C]/50 backdrop-blur-xs z-10">
              <Loader2 className="animate-spin text-blue-600" size={36} />
            </div>
          )}

          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-gray-50 dark:bg-[#1A1D24] border-b border-gray-200 dark:border-gray-800 text-sm font-semibold text-gray-600 dark:text-gray-300">
                  <th className="px-4 py-4 w-14 text-center">Status</th>
                  <th className="px-4 py-4">Title</th>
                  <th className="px-4 py-4 w-28 text-center">Difficulty</th>
                  <th className="px-4 py-4 hidden md:table-cell">Acceptance</th>
                </tr>
              </thead>
              <tbody className="text-sm">
                {problems.length === 0 && !isLoading ? (
                  <tr>
                    <td colSpan="4" className="text-center py-8 text-gray-500">
                      No problems found matching your criteria.
                    </td>
                  </tr>
                ) : (
                  problems.map((problem) => {
                    const isSolved = solvedIds.has(Number(problem.id));
                    return (
                      <tr
                        key={problem.id}
                        onClick={() => handleRowClick(problem.id)}
                        className={`border-b border-gray-100 dark:border-gray-800/50 transition-colors cursor-pointer group ${
                          isSolved
                            ? 'bg-emerald-50/40 dark:bg-emerald-950/15 hover:bg-emerald-50/80 dark:hover:bg-emerald-950/25'
                            : 'hover:bg-gray-50 dark:hover:bg-[#1A1D24]'
                        }`}
                      >
                        <td className="px-4 py-4 text-center">
                          {isSolved ? (
                            <CheckCircle2
                              size={18}
                              className="text-emerald-600 dark:text-emerald-400 mx-auto"
                              title="Solved"
                            />
                          ) : (
                            <Circle
                              size={18}
                              className="text-gray-300 dark:text-gray-600 mx-auto group-hover:text-gray-400 transition-colors"
                              title="Unsolved"
                            />
                          )}
                        </td>
                        <td className="px-4 py-4 font-medium text-gray-900 dark:text-gray-100 group-hover:text-blue-600 dark:group-hover:text-blue-400 transition-colors">
                          <div className="flex items-center gap-2.5">
                            <span>
                              {problem.id}. {problem.title}
                            </span>
                            {isSolved && (
                              <span className="px-2 py-0.5 text-[11px] font-semibold rounded-full bg-emerald-100 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300">
                                Solved
                              </span>
                            )}
                          </div>
                        </td>
                        <td className="px-4 py-4 text-center">
                          <span
                            className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold ${getDifficultyColor(
                              problem.difficulty
                            )}`}
                          >
                            {problem.difficulty}
                          </span>
                        </td>
                        <td className="px-4 py-4 text-gray-500 dark:text-gray-400 hidden md:table-cell">
                          {problem.totalAttempts > 0
                            ? `${((problem.successfulAttempts / problem.totalAttempts) * 100).toFixed(1)}%`
                            : '0.0%'}
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </div>

        <div className="flex items-center justify-between bg-white dark:bg-[#12141C] border border-gray-200 dark:border-gray-800 rounded-xl px-4 py-3 shadow-sm">
          <span className="text-sm text-gray-600 dark:text-gray-400">
            Showing{' '}
            <span className="font-semibold text-gray-900 dark:text-white">
              {totalElements > 0 ? startIndex + 1 : 0}
            </span>{' '}
            to{' '}
            <span className="font-semibold text-gray-900 dark:text-white">
              {Math.min(startIndex + ITEMS_PER_PAGE, totalElements)}
            </span>{' '}
            of <span className="font-semibold text-gray-900 dark:text-white">{totalElements}</span>{' '}
            problems
          </span>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
              disabled={currentPage === 1 || isLoading}
              className="p-1.5 rounded-md border border-gray-200 dark:border-gray-700 text-gray-600 dark:text-gray-400 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
            >
              <ChevronLeft size={18} />
            </button>
            <span className="text-sm font-medium px-2 text-gray-900 dark:text-white">
              Page {currentPage} of {Math.max(1, totalPages)}
            </span>
            <button
              type="button"
              onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
              disabled={currentPage >= totalPages || isLoading}
              className="p-1.5 rounded-md border border-gray-200 dark:border-gray-700 text-gray-600 dark:text-gray-400 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
            >
              <ChevronRight size={18} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Problems;