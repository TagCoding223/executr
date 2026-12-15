import React, { useState } from 'react';
import {
    Sun,
    Moon,
    Menu,
    X,
    Code2,
    BookOpenCheck,
    User,
    LogIn,
    UserPlus,
    HandFist,
    Flame
} from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';
import { useStreak } from '../../context/StreakContext';
import { Link, useNavigate } from 'react-router-dom';
import { useNotification } from '../shared/NotificationProvider';
import { getAccessToken, logoutRequest } from '../../api/httpClient';

const Navbar = () => {
    const isAuthenticated = Boolean(getAccessToken());
    const navigate = useNavigate();
    const { streak, active, resetStreak } = useStreak();
    const { notify } = useNotification();

    const handleLogout = async () => {
        const isBackendLoggedOut = await logoutRequest();
        resetStreak();
        notify('Signed out successfully.', 'info', 3000);
        navigate('/auth');
        if (isBackendLoggedOut) {
            // console.log("Logged out from both frontend and backend successfully!");
        } else {
            // console.log("Frontend cleared, but backend logout failed.");
        }

    };

    const { isDark, toggleTheme } = useTheme();
    const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false);

    const navLinks = [
        { name: 'Playground', icon: <Code2 size={18} />, to: '/playground' },
        { name: 'Problems', icon: <BookOpenCheck size={18} />, to: '/problems' },
        { name: 'Profile', icon: <User size={18} />, to: '/profile' },
        { name: 'Propose Problem', icon: <HandFist size={18} />, to: '/problems/propose' },
    ];

    const renderStreakBadge = () => {
        if (!isAuthenticated) return null;
        return (
            <div
                title={active ? `Active streak: ${streak} day(s)` : `Streak: ${streak} day(s) (inactive)`}
                className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-sm font-semibold transition-colors ${active && streak > 0
                    ? 'bg-orange-50 dark:bg-orange-950/30 border-orange-200 dark:border-orange-800/60 text-orange-600 dark:text-orange-400'
                    : 'bg-gray-100 dark:bg-gray-800 border-gray-200 dark:border-gray-700 text-gray-500 dark:text-gray-400'
                    }`}
            >
                <Flame
                    size={17}
                    className={active && streak > 0 ? 'fill-orange-500 text-orange-500' : 'text-gray-400'}
                />
                <span>{streak}</span>
            </div>
        );
    };

    return (
        <nav className="sticky top-0 z-50 w-full bg-white dark:bg-gray-900 border-b border-gray-200 dark:border-gray-800 transition-colors duration-200">
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
                <div className="flex justify-between items-center h-16">

                    {/* Logo Section */}
                    <div className="shrink-0 flex items-center cursor-pointer">
                        <Link to="/">
                            <span className="text-2xl font-bold font-sans tracking-tight">
                                <span className="text-blue-600 dark:text-blue-500">Exec</span>
                                <span className="text-black dark:text-white">utr</span>
                            </span>
                        </Link>
                    </div>

                    {/* Desktop Navigation Links */}
                    <div className="hidden md:flex items-center space-x-8">
                        {navLinks.map((link) => (
                            <Link
                                key={link.name}
                                to={link.to}
                                className="flex items-center gap-2 text-gray-600 dark:text-gray-300 hover:text-blue-600 dark:hover:text-blue-400 font-medium transition-colors"
                            >
                                {link.icon}
                                {link.name}
                            </Link>
                        ))}
                    </div>

                    {/* Desktop Right Side (Streak + Theme + Auth) */}
                    <div className="hidden md:flex items-center space-x-3">
                        {renderStreakBadge()}

                        <button
                            type="button"
                            onClick={toggleTheme}
                            className="p-2 rounded-lg text-gray-500 hover:bg-gray-100 dark:text-gray-400 dark:hover:bg-gray-800 transition-colors"
                            aria-label="Toggle Theme"
                        >
                            {isDark ? <Sun size={20} /> : <Moon size={20} />}
                        </button>

                        {isAuthenticated ? (
                            <button
                                type="button"
                                onClick={handleLogout}
                                className="flex items-center gap-2 px-4 py-2 text-sm font-medium text-red-600 hover:bg-red-50 dark:hover:bg-red-900/20 rounded-lg transition-colors"
                            >
                                Logout
                            </button>
                        ) : (
                            <div className="flex items-center space-x-2">
                                <Link to="/auth">
                                    <button type="button" className="flex items-center gap-2 px-4 py-2 text-sm font-medium text-gray-700 dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-800 rounded-lg transition-colors">
                                        <LogIn size={16} />
                                        Login
                                    </button>
                                </Link>
                                <Link to="/auth">
                                    <button type="button" className="flex items-center gap-2 px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors shadow-sm">
                                        <UserPlus size={16} />
                                        Sign Up
                                    </button>
                                </Link>
                            </div>
                        )}
                    </div>

                    {/* Mobile Right Side (Streak + Theme + Menu Button) */}
                    <div className="md:hidden flex items-center gap-2.5">
                        {renderStreakBadge()}
                        <button
                            type="button"
                            onClick={toggleTheme}
                            className="p-2 rounded-lg text-gray-500 hover:bg-gray-100 dark:text-gray-400 dark:hover:bg-gray-800 transition-colors"
                        >
                            {isDark ? <Sun size={20} /> : <Moon size={20} />}
                        </button>
                        <button
                            type="button"
                            onClick={() => setIsMobileMenuOpen(!isMobileMenuOpen)}
                            className="text-gray-500 hover:text-gray-700 dark:text-gray-400 dark:hover:text-white"
                        >
                            {isMobileMenuOpen ? <X size={24} /> : <Menu size={24} />}
                        </button>
                    </div>
                </div>
            </div>

            {/* Mobile Menu Dropdown */}
            {isMobileMenuOpen && (
                <div className="md:hidden bg-white dark:bg-gray-900 border-b border-gray-200 dark:border-gray-800 px-4 pt-2 pb-4 space-y-1 shadow-lg">
                    {navLinks.map((link) => (
                        <Link
                            key={link.name}
                            to={link.to}
                            onClick={() => setIsMobileMenuOpen(false)}
                            className="flex items-center gap-3 px-3 py-3 rounded-md text-base font-medium text-gray-700 dark:text-gray-200 hover:text-blue-600 dark:hover:text-blue-400 hover:bg-gray-50 dark:hover:bg-gray-800 transition-colors"
                        >
                            {link.icon}
                            {link.name}
                        </Link>
                    ))}
                    <div className="pt-4 mt-2 border-t border-gray-200 dark:border-gray-700 flex flex-col gap-2">
                        {!isAuthenticated ? (
                            <>
                                <Link to="/auth" onClick={() => setIsMobileMenuOpen(false)}>
                                    <button type="button" className="flex items-center justify-center gap-2 w-full px-4 py-2 text-base font-medium text-gray-700 dark:text-gray-200 bg-gray-50 dark:bg-gray-800 hover:bg-gray-100 dark:hover:bg-gray-700 rounded-lg transition-colors">
                                        <LogIn size={18} />
                                        Login
                                    </button>
                                </Link>
                                <Link to="/auth" onClick={() => setIsMobileMenuOpen(false)}>
                                    <button type="button" className="flex items-center justify-center gap-2 w-full px-4 py-2 text-base font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors">
                                        <UserPlus size={18} />
                                        Sign Up
                                    </button>
                                </Link>
                            </>
                        ) : (
                            <button
                                type="button"
                                onClick={handleLogout}
                                className="flex items-center justify-center gap-2 w-full px-4 py-2 text-base font-medium text-red-600 bg-red-50 dark:bg-red-900/10 hover:bg-red-100 dark:hover:bg-red-900/20 rounded-lg transition-colors"
                            >
                                Logout
                            </button>
                        )}
                    </div>
                </div>
            )}
        </nav>
    );
};

export default Navbar;