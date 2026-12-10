import React, { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ShieldCheck,
  Clock,
  CheckCircle2,
  XCircle,
  Search,
  Eye,
  Trash2,
  ChevronLeft,
  ChevronRight,
  Loader2,
  RotateCcw
} from 'lucide-react';
import { useNotification } from '../components/shared/NotificationProvider';

const BACKEND_BASE_URL = import.meta.env.VITE_BACKEND_BASE_URL || 'http://localhost:8080/';
const PAGE_SIZE = 10;

const TABS = [
  { key: 'PENDING', label: 'Pending', icon: Clock },
  { key: 'APPROVED', label: 'Approved', icon: CheckCircle2 },
  { key: 'REJECTED', label: 'Rejected', icon: XCircle }
];

const AdminDashboard = () => {
  const navigate = useNavigate();
  const { notify } = useNotification();

  const [stats, setStats] = useState({ pending: 0, approved: 0, rejected: 0 });
  const [activeTab, setActiveTab] = useState('PENDING');
  const [loadedTabs, setLoadedTabs] = useState({ PENDING: true, APPROVED: false, REJECTED: false });

  const [proposals, setProposals] = useState([]);
  const [pageByTab, setPageByTab] = useState({ PENDING: 0, APPROVED: 0, REJECTED: 0 });
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const [searchTerm, setSearchTerm] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [isInitialLoading, setIsInitialLoading] = useState(true);
  const [isTableLoading, setIsTableLoading] = useState(false);
  const [busyId, setBusyId] = useState(null);

  const getBaseUrl = () =>
    BACKEND_BASE_URL.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL}/`;

  const getAuthHeaders = () => {
    const token = localStorage.getItem('token');
    return token ? { Authorization: `Bearer ${token}` } : {};
  };

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchTerm.trim());
      setPageByTab(prev => ({ ...prev, [activeTab]: 0 }));
    }, 300);
    return () => clearTimeout(timer);
  }, [searchTerm, activeTab]);

  const fetchStats = useCallback(async () => {
    try {
      const res = await fetch(`${getBaseUrl()}api/admin/stats`, {
        headers: getAuthHeaders()
      });
      if (res.ok) {
        setStats(await res.json());
      }
    } catch (error) {
      console.error('Failed to fetch stats:', error);
    }
  }, []);

  const fetchTabProposals = useCallback(async (tabKey, pageIndex, searchValue, initial = false) => {
    if (initial) {
      setIsInitialLoading(true);
    } else {
      setIsTableLoading(true);
    }

    try {
      const params = new URLSearchParams({
        status: tabKey,
        page: String(pageIndex),
        size: String(PAGE_SIZE)
      });
      if (searchValue) {
        params.set('search', searchValue);
      }

      const res = await fetch(`${getBaseUrl()}api/admin/proposals?${params.toString()}`, {
        headers: getAuthHeaders()
      });

      if (res.ok) {
        const data = await res.json();
        setProposals(data.content || []);
        setTotalPages(Math.max(1, data.totalPages || 1));
        setTotalElements(data.totalElements || 0);
      } else {
        notify(`Failed to load ${tabKey.toLowerCase()} proposals.`, 'alert', 5000);
      }
    } catch (error) {
      console.error(`Error fetching ${tabKey} proposals:`, error);
      notify(`Network error while loading ${tabKey.toLowerCase()} proposals.`, 'alert', 5000);
    } finally {
      setIsInitialLoading(false);
      setIsTableLoading(false);
    }
  }, [notify]);

  useEffect(() => {
    fetchStats();
    fetchTabProposals('PENDING', 0, '', true);
  }, [fetchStats, fetchTabProposals]);

  useEffect(() => {
    if (isInitialLoading) return;
    if (!loadedTabs[activeTab]) return;
    fetchTabProposals(activeTab, pageByTab[activeTab] ?? 0, debouncedSearch, false);
  }, [activeTab, pageByTab, debouncedSearch, loadedTabs, isInitialLoading, fetchTabProposals]);

  const handleTabSelect = (tabKey) => {
    setActiveTab(tabKey);
    setLoadedTabs(prev => ({ ...prev, [tabKey]: true }));
  };

  const handlePageChange = (nextPage) => {
    const clamped = Math.max(0, Math.min(nextPage, totalPages - 1));
    setPageByTab(prev => ({ ...prev, [activeTab]: clamped }));
  };

  const handleOpenReview = (proposalId) => {
    navigate(`/admin/proposal/${proposalId}`);
  };

  const handleMoveToPending = async (proposal) => {
    const confirmMsg =
      activeTab === 'APPROVED'
        ? `Unlive "${proposal.title}" by deleting it from the problems table and moving it to Pending?`
        : `Move rejected proposal "${proposal.title}" back to Pending?`;

    if (!window.confirm(confirmMsg)) return;

    setBusyId(proposal.id);
    try {
      const res = await fetch(`${getBaseUrl()}api/admin/proposals/${proposal.id}/move-to-pending`, {
        method: 'POST',
        headers: getAuthHeaders()
      });

      if (res.ok) {
        notify(
          activeTab === 'APPROVED'
            ? 'Removed from live problems and moved to Pending.'
            : 'Proposal moved to Pending.',
          'success',
          4000
        );
        await fetchStats();
        await fetchTabProposals(activeTab, pageByTab[activeTab] ?? 0, debouncedSearch, false);
      } else {
        notify('Failed to move proposal to Pending.', 'alert', 5000);
      }
    } catch (error) {
      console.error('Error moving proposal to pending:', error);
      notify('Network error while moving proposal to Pending.', 'alert', 5000);
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (proposal) => {
    if (!window.confirm(`Permanently delete proposal "${proposal.title}"?`)) return;

    setBusyId(proposal.id);
    try {
      const res = await fetch(`${getBaseUrl()}api/admin/proposals/${proposal.id}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
      });

      if (res.ok) {
        notify('Proposal deleted successfully.', 'success', 4000);
        await fetchStats();
        await fetchTabProposals(activeTab, pageByTab[activeTab] ?? 0, debouncedSearch, false);
      } else {
        notify('Failed to delete proposal.', 'alert', 5000);
      }
    } catch (error) {
      console.error('Error deleting proposal:', error);
      notify('Network error while deleting proposal.', 'alert', 5000);
    } finally {
      setBusyId(null);
    }
  };

  if (isInitialLoading) {
    return (
      <div className="min-h-screen flex justify-center items-center bg-gray-50 dark:bg-[#0B0D14]">
        <Loader2 className="animate-spin text-blue-600" size={40} />
      </div>
    );
  }

  const currentPage = pageByTab[activeTab] ?? 0;
  const startIndex = currentPage * PAGE_SIZE;

  return (
    <div className="min-h-screen bg-gray-50 dark:bg-[#0B0D14] text-gray-900 dark:text-gray-100 p-6 sm:p-8">
      <div className="max-w-7xl mx-auto space-y-8">

        {/* Header */}
        <div className="flex items-center gap-3 border-b border-gray-200 dark:border-gray-800 pb-4">
          <ShieldCheck size={32} className="text-blue-600" />
          <h1 className="text-3xl font-bold">Admin Workspace</h1>
        </div>

        {/* Stats Row */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-500">Pending Review</p>
              <p className="text-3xl font-bold">{stats.pending}</p>
            </div>
            <div className="p-3 bg-yellow-100 dark:bg-yellow-900/20 text-yellow-600 rounded-lg">
              <Clock size={24} />
            </div>
          </div>
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-500">Total Approved</p>
              <p className="text-3xl font-bold text-green-600">{stats.approved}</p>
            </div>
            <div className="p-3 bg-green-100 dark:bg-green-900/20 text-green-600 rounded-lg">
              <CheckCircle2 size={24} />
            </div>
          </div>
          <div className="bg-white dark:bg-[#12141C] p-6 rounded-xl border border-gray-200 dark:border-gray-800 flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-500">Total Rejected</p>
              <p className="text-3xl font-bold text-red-600">{stats.rejected}</p>
            </div>
            <div className="p-3 bg-red-100 dark:bg-red-900/20 text-red-600 rounded-lg">
              <XCircle size={24} />
            </div>
          </div>
        </div>

        {/* Tabs + Search + Table */}
        <div className="bg-white dark:bg-[#12141C] rounded-xl border border-gray-200 dark:border-gray-800 overflow-hidden">
          <div className="p-4 border-b border-gray-200 dark:border-gray-800 flex flex-col md:flex-row md:justify-between md:items-center gap-4">
            <div className="flex gap-2 bg-gray-100 dark:bg-[#1A1D24] p-1 rounded-lg w-fit">
              {TABS.map(({ key, label, icon: Icon }) => {
                const isActive = activeTab === key;
                return (
                  <button
                    key={key}
                    type="button"
                    onClick={() => handleTabSelect(key)}
                    className={`flex items-center gap-2 px-4 py-1.5 rounded-md text-sm font-medium transition-colors ${
                      isActive
                        ? 'bg-blue-600 text-white shadow-xs'
                        : 'text-gray-600 dark:text-gray-300 hover:bg-gray-200/70 dark:hover:bg-gray-800'
                    }`}
                  >
                    <Icon size={15} />
                    <span>{label}</span>
                  </button>
                );
              })}
            </div>

            <div className="relative w-full md:w-72">
              <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
              <input
                type="text"
                placeholder={`Search ${activeTab.toLowerCase()} proposals...`}
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                className="w-full pl-9 pr-4 py-1.5 text-sm bg-white dark:bg-[#1A1D24] border border-gray-200 dark:border-gray-700 rounded-md outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
          </div>

          <div className="relative min-h-48">
            {isTableLoading && (
              <div className="absolute inset-0 flex justify-center items-center bg-white/60 dark:bg-[#12141C]/60 backdrop-blur-xs z-10">
                <Loader2 className="animate-spin text-blue-600" size={28} />
              </div>
            )}

            {proposals.length === 0 ? (
              <div className="p-10 text-center text-gray-500">
                No {activeTab.toLowerCase()} proposals found.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="bg-gray-50 dark:bg-[#1A1D24] text-gray-500">
                    <tr>
                      <th className="px-6 py-3 font-medium">Title</th>
                      <th className="px-6 py-3 font-medium">Difficulty</th>
                      <th className="px-6 py-3 font-medium">Submitter IP</th>
                      {activeTab === 'REJECTED' && (
                        <th className="px-6 py-3 font-medium">Feedback</th>
                      )}
                      <th className="px-6 py-3 font-medium text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-200 dark:divide-gray-800">
                    {proposals.map((prop) => (
                      <tr key={prop.id} className="hover:bg-gray-50 dark:hover:bg-[#1A1D24]/50">
                        <td className="px-6 py-4 font-medium">{prop.title}</td>
                        <td className="px-6 py-4">
                          <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-gray-100 dark:bg-gray-800">
                            {prop.difficulty}
                          </span>
                        </td>
                        <td className="px-6 py-4 font-mono text-gray-500">{prop.submitterIp}</td>
                        {activeTab === 'REJECTED' && (
                          <td className="px-6 py-4 text-gray-500 max-w-xs truncate">
                            {prop.adminFeedback || '—'}
                          </td>
                        )}
                        <td className="px-6 py-4 text-right space-x-2 whitespace-nowrap">
                          {activeTab === 'PENDING' && (
                            <>
                              <button
                                type="button"
                                onClick={() => handleOpenReview(prop.id)}
                                className="inline-flex items-center gap-1 px-3 py-1.5 bg-blue-50 dark:bg-blue-900/20 text-blue-600 rounded-md hover:bg-blue-100 font-medium"
                              >
                                <Eye size={14} /> Review
                              </button>
                              <button
                                type="button"
                                disabled={busyId === prop.id}
                                onClick={() => handleDelete(prop)}
                                className="inline-flex items-center gap-1 px-3 py-1.5 bg-red-50 dark:bg-red-900/20 text-red-600 rounded-md hover:bg-red-100 font-medium disabled:opacity-50"
                              >
                                <Trash2 size={14} /> Delete
                              </button>
                            </>
                          )}

                          {activeTab === 'APPROVED' && (
                            <button
                              type="button"
                              disabled={busyId === prop.id}
                              onClick={() => handleMoveToPending(prop)}
                              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-amber-50 dark:bg-amber-900/20 text-amber-700 dark:text-amber-300 rounded-md hover:bg-amber-100 font-medium disabled:opacity-50"
                            >
                              <RotateCcw size={14} /> Move to Pending (Unlive)
                            </button>
                          )}

                          {activeTab === 'REJECTED' && (
                            <>
                              <button
                                type="button"
                                disabled={busyId === prop.id}
                                onClick={() => handleMoveToPending(prop)}
                                className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-amber-50 dark:bg-amber-900/20 text-amber-700 dark:text-amber-300 rounded-md hover:bg-amber-100 font-medium disabled:opacity-50"
                              >
                                <RotateCcw size={14} /> Move to Pending
                              </button>
                              <button
                                type="button"
                                disabled={busyId === prop.id}
                                onClick={() => handleDelete(prop)}
                                className="inline-flex items-center gap-1 px-3 py-1.5 bg-red-50 dark:bg-red-900/20 text-red-600 rounded-md hover:bg-red-100 font-medium disabled:opacity-50"
                              >
                                <Trash2 size={14} /> Delete
                              </button>
                            </>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* Pagination Footer */}
          <div className="px-6 py-3.5 border-t border-gray-200 dark:border-gray-800 flex items-center justify-between text-sm">
            <span className="text-gray-500">
              Showing{' '}
              <strong className="text-gray-900 dark:text-white">
                {totalElements > 0 ? startIndex + 1 : 0}
              </strong>{' '}
              to{' '}
              <strong className="text-gray-900 dark:text-white">
                {Math.min(startIndex + PAGE_SIZE, totalElements)}
              </strong>{' '}
              of <strong className="text-gray-900 dark:text-white">{totalElements}</strong>
            </span>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => handlePageChange(currentPage - 1)}
                disabled={currentPage === 0 || isTableLoading}
                className="p-1.5 rounded-md border border-gray-200 dark:border-gray-700 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-40"
              >
                <ChevronLeft size={16} />
              </button>
              <span className="px-2 font-medium">
                Page {currentPage + 1} of {totalPages}
              </span>
              <button
                type="button"
                onClick={() => handlePageChange(currentPage + 1)}
                disabled={currentPage + 1 >= totalPages || isTableLoading}
                className="p-1.5 rounded-md border border-gray-200 dark:border-gray-700 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-40"
              >
                <ChevronRight size={16} />
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AdminDashboard;