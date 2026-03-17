import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import { Header } from './components/Header';
import { Footer } from './components/Footer';
import { Home } from './components/Home';
import { PostDetail } from './components/PostDetail';
import { Login } from './pages/Login';
import { Register } from './pages/Register';
import { Profile } from './pages/Profile';
import { Messages } from './pages/Messages';
import { Notifications } from './pages/Notifications';
import { AuthProvider } from './context/AuthContext';
import { CategoryProvider } from './context/CategoryContext';

import { About } from './pages/About';
import { Write } from './pages/Write';
import { Contact } from './pages/Contact';

export default function App() {
  return (
    <AuthProvider>
      <CategoryProvider>
        <Router>
          <div className="flex min-h-screen flex-col bg-paper text-ink font-sans selection:bg-accent/20 selection:text-ink">
            <Header />
            <main className="flex-1">
              <Routes>
                <Route path="/" element={<Home />} />
                <Route path="/post/:id" element={<PostDetail />} />
                <Route path="/about" element={<About />} />
                <Route path="/write" element={<Write />} />
                <Route path="/login" element={<Login />} />
                <Route path="/register" element={<Register />} />
                <Route path="/profile/me" element={<Profile />} />
                <Route path="/profile/:id" element={<Profile />} />
                <Route path="/messages" element={<Messages />} />
                <Route path="/notifications" element={<Notifications />} />
                <Route path="/contact" element={<Contact />} />
              </Routes>
            </main>
            <Footer />
          </div>
        </Router>
      </CategoryProvider>
    </AuthProvider>
  );
}
