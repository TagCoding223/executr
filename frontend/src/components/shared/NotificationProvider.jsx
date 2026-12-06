import React, { createContext, useContext, useState, useCallback, useEffect, useRef } from 'react';
import { X, AlertCircle, AlertTriangle, Info, CheckCircle2 } from 'lucide-react';

const NotificationContext = createContext(null);

const TYPE_STYLES = {
  alert: {
    container: 'bg-red-50/95 dark:bg-[#1A1114]/95 border-red-200 dark:border-red-900/60 text-red-800 dark:text-red-200',
    iconColor: 'text-red-600 dark:text-red-400',
    progressBar: 'bg-red-600 dark:bg-red-500',
    closeHover: 'hover:bg-red-100 dark:hover:bg-red-900/40',
    Icon: AlertCircle
  },
  warning: {
    container: 'bg-amber-50/95 dark:bg-[#1C170E]/95 border-amber-200 dark:border-amber-900/60 text-amber-800 dark:text-amber-200',
    iconColor: 'text-amber-600 dark:text-amber-400',
    progressBar: 'bg-amber-500 dark:bg-amber-400',
    closeHover: 'hover:bg-amber-100 dark:hover:bg-amber-900/40',
    Icon: AlertTriangle
  },
  success: {
    container: 'bg-emerald-50/95 dark:bg-[#0F1A15]/95 border-emerald-200 dark:border-emerald-900/60 text-emerald-800 dark:text-emerald-200',
    iconColor: 'text-emerald-600 dark:text-emerald-400',
    progressBar: 'bg-emerald-600 dark:bg-emerald-500',
    closeHover: 'hover:bg-emerald-100 dark:hover:bg-emerald-900/40',
    Icon: CheckCircle2
  },
  info: {
    container: 'bg-blue-50/95 dark:bg-[#101622]/95 border-blue-200 dark:border-blue-900/60 text-blue-800 dark:text-blue-200',
    iconColor: 'text-blue-600 dark:text-blue-400',
    progressBar: 'bg-blue-600 dark:bg-blue-500',
    closeHover: 'hover:bg-blue-100 dark:hover:bg-blue-900/40',
    Icon: Info
  }
};

const NotificationCard = ({ id, message, type = 'info', duration = 4000, onDismiss }) => {
  const [entered, setEntered] = useState(false);
  const [progress, setProgress] = useState(100);
  const [isPaused, setIsPaused] = useState(false);

  const remainingRef = useRef(duration);
  const lastTickRef = useRef(null);
  const dismissedRef = useRef(false);

  const style = TYPE_STYLES[type] || TYPE_STYLES.info;
  const { Icon } = style;

  const triggerDismiss = useCallback(() => {
    if (dismissedRef.current) return;
    dismissedRef.current = true;
    setEntered(false);
    setTimeout(() => {
      onDismiss(id);
    }, 260);
  }, [id, onDismiss]);

  // Smooth swipe-in from top
  useEffect(() => {
    const raf = requestAnimationFrame(() => setEntered(true));
    return () => cancelAnimationFrame(raf);
  }, []);

  // Proportional top-border timer & auto-dismiss
  useEffect(() => {
    if (!duration || duration <= 0 || isPaused) {
      lastTickRef.current = null;
      return;
    }

    let frameId;
    const step = (timestamp) => {
      if (lastTickRef.current === null) {
        lastTickRef.current = timestamp;
      }
      const delta = timestamp - lastTickRef.current;
      lastTickRef.current = timestamp;

      remainingRef.current = Math.max(0, remainingRef.current - delta);
      const pct = (remainingRef.current / duration) * 100;
      setProgress(pct);

      if (remainingRef.current <= 0) {
        triggerDismiss();
      } else {
        frameId = requestAnimationFrame(step);
      }
    };

    frameId = requestAnimationFrame(step);
    return () => cancelAnimationFrame(frameId);
  }, [duration, isPaused, triggerDismiss]);

  return (
    <div
      role="status"
      aria-live="polite"
      onMouseEnter={() => setIsPaused(true)}
      onMouseLeave={() => setIsPaused(false)}
      className={`pointer-events-auto relative w-[92vw] max-w-md h-auto overflow-hidden rounded-xl border shadow-xl backdrop-blur-md transition-all duration-300 ease-out ${
        style.container
      } ${
        entered
          ? 'translate-y-0 opacity-100'
          : '-translate-y-8 opacity-0'
      }`}
    >
      {/* Top border progress indicator */}
      {duration > 0 && (
        <div className="w-full h-1 bg-black/5 dark:bg-white/10">
          <div
            className={`h-full ${style.progressBar}`}
            style={{ width: `${progress}%` }}
          />
        </div>
      )}

      {/* Body with auto height so full message is always visible */}
      <div className="flex items-start gap-3 px-4 py-3.5">
        <Icon size={20} className={`shrink-0 mt-0.5 ${style.iconColor}`} />

        <div className="flex-1 text-sm leading-relaxed wrap-break-word whitespace-pre-line">
          {message}
        </div>

        <button
          type="button"
          onClick={triggerDismiss}
          aria-label="Close notification"
          className={`shrink-0 p-1 rounded-lg transition-colors ${style.closeHover}`}
        >
          <X size={16} />
        </button>
      </div>
    </div>
  );
};

export const NotificationProvider = ({ children }) => {
  const [notifications, setNotifications] = useState([]);

  const dismissNotification = useCallback((id) => {
    setNotifications((prev) => prev.filter((item) => item.id !== id));
  }, []);

  /**
   * Global trigger function
   * @param {string} message - Text/message to display
   * @param {'alert'|'warning'|'info'|'success'} [type='info'] - Notification style
   * @param {number} [time=4000] - Auto-dismiss duration in milliseconds (0 disables auto-dismiss)
   */
  const notify = useCallback((message, type = 'info', time = 4000) => {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    setNotifications((prev) => [...prev, { id, message, type, duration: time }]);
    return id;
  }, []);

  return (
    <NotificationContext.Provider value={{ notify, dismiss: dismissNotification }}>
      {children}

      {/* Top-centered fixed container */}
      <div className="pointer-events-none fixed top-4 left-1/2 -translate-x-1/2 z-9999 flex flex-col items-center gap-2.5">
        {notifications.map((item) => (
          <NotificationCard
            key={item.id}
            id={item.id}
            message={item.message}
            type={item.type}
            duration={item.duration}
            onDismiss={dismissNotification}
          />
        ))}
      </div>
    </NotificationContext.Provider>
  );
};

export const useNotification = () => {
  const ctx = useContext(NotificationContext);
  if (!ctx) {
    throw new Error('useNotification must be used within a NotificationProvider');
  }
  return ctx;
};