import React, { Suspense, lazy } from 'react';
import { Routes, Route, Outlet } from 'react-router-dom';

// components import
import { PrivateRoute, PublicRoute, AdminRoute } from './components/RouteGuards';
import TopLoadingBar from './components/shared/TopLoadingBar';
import Navbar from './components/shared/Navbar';

// pages



// Dynamically import pages using React.lazy
const Home = lazy(() => import('./pages/Home'));
const CodeEditor = lazy(() => import('./components/CodeEditor'));
const Auth = lazy(() => import('./pages/Auth'));
const EditorWorkspace = lazy(() => import('./pages/EditorWorkspace'));
const Problems = lazy(() => import('./pages/Problems'));
const Profile = lazy(() => import('./pages/Profile'));
const AdminDashboard = lazy(() => import('./pages/AdminDashboard'));
const ProposeProblem = lazy(() => import('./pages/ProposeProblem'));
const AdminProposalReview = lazy(() => import('./pages/AdminProposalReview'));
const ProblemWorkspace = lazy(() => import('./pages/ProblemWorkspace'));

// Layout component for pages that require the standard Navbar
const MainLayout = () => {
  return (
    <>
      <Navbar />
      <Outlet /> {/* This is where the nested routes will render */}
    </>
  );
};

function App() {
  return (

    <Suspense fallback={<TopLoadingBar />}>
      <Routes>
        {/* Strictly Public Routes (Only accessible when logged OUT) */}
        <Route element={<PublicRoute />}>
          <Route path="/auth" element={<Auth />} />
        </Route>

        {/* Routes with the Global Navbar */}
        <Route element={<MainLayout />}>
          {/* Accessible to anyone */}
          <Route path="/" element={<Home />} />
          <Route path="/problems" element={<Problems />} />
          <Route path="/problems/propose" element={<ProposeProblem />} />
          
          {/* Accessible ONLY when logged IN */}
          <Route element={<PrivateRoute />}>
            <Route path="/profile" element={<Profile />} />
          </Route>

          <Route path="/playground" element={<EditorWorkspace mode="playground" />} />
          <Route path="/problem/:id" element={<ProblemWorkspace />} />
        </Route>

        {/* Admin Routes */}
        <Route element={<MainLayout />}>
          <Route element={<AdminRoute />}>
            <Route path="/admin" element={<AdminDashboard />} />
            <Route path="/admin/proposal/:id" element={<AdminProposalReview />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  );
}

export default App;