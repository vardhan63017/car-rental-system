import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './context/AuthContext'
import SiteLayout from './layouts/SiteLayout'
import DashboardLayout from './layouts/DashboardLayout'
import ProtectedRoute from './components/ProtectedRoute'
import Landing from './pages/Landing'
import BrowseCars from './pages/BrowseCars'
import CarDetails from './pages/CarDetails'
import Login from './pages/Login'
import Register from './pages/Register'
import VerifyOtp from './pages/VerifyOtp'
import CustomerDashboard from './pages/CustomerDashboard'
import CustomerBookings from './pages/CustomerBookings'
import Profile from './pages/Profile'
import AdminDashboard from './pages/AdminDashboard'
import AdminCars from './pages/AdminCars'
import AdminBookings from './pages/AdminBookings'
import AdminCustomers from './pages/AdminCustomers'
import Legal from './pages/Legal'
import NotFound from './pages/NotFound'

export default function App() {
  return (
    <Routes>
      <Route element={<SiteLayout />}>
        <Route path="/" element={<Landing />} />
        <Route path="/cars" element={<BrowseCars />} />
        <Route path="/cars/:id" element={<CarDetails />} />
        <Route path="/terms" element={<Legal kind="terms" />} />
        <Route path="/privacy" element={<Legal kind="privacy" />} />
      </Route>

      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route path="/verify-otp" element={<VerifyOtp />} />

      <Route element={<ProtectedRoute role="USER" />}>
        <Route element={<DashboardLayout role="USER" />}>
          <Route path="/user/dashboard" element={<CustomerDashboard />} />
          <Route path="/user/bookings" element={<CustomerBookings />} />
          <Route path="/user/profile" element={<Profile />} />
        </Route>
      </Route>

      <Route element={<ProtectedRoute role="ADMIN" />}>
        <Route element={<DashboardLayout role="ADMIN" />}>
          <Route path="/admin/dashboard" element={<AdminDashboard />} />
          <Route path="/admin/cars" element={<AdminCars />} />
          <Route path="/admin/bookings" element={<AdminBookings />} />
          <Route path="/admin/customers" element={<AdminCustomers />} />
        </Route>
      </Route>

      <Route path="/dashboard" element={<RoleRedirect />} />
      <Route path="*" element={<NotFound />} />
    </Routes>
  )
}

function RoleRedirect() {
  const { user, loading } = useAuth()
  if (loading) return <div className="p-8 text-center text-slate-500">Loading…</div>
  if (!user) return <Navigate to="/login" replace />
  return <Navigate to={user.role === 'ADMIN' ? '/admin/dashboard' : '/user/dashboard'} replace />
}
