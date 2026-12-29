import { BrowserRouter as Router, Navigate, Routes, Route } from 'react-router-dom';
import { osgiReadOnly } from './services/api';
import Navigation from './components/Navigation';
import Home from './pages/Home';
import Trips from './pages/Trips';
import CreateTrip from './pages/CreateTrip';
import TripDetails from './pages/TripDetails';
import './App.css';

function App() {
  return (
    <Router>
      <div className="app">
        <Navigation />
        <main className="main-content">
          <Routes>
            <Route path="/" element={<Home />} />
            <Route path="/trips" element={<Trips />} />
            <Route path="/create-trip" element={osgiReadOnly ? <Navigate to="/trips" replace /> : <CreateTrip />} />
            <Route path="/trips/:id" element={<TripDetails />} />
          </Routes>
        </main>
      </div>
    </Router>
  );
}

export default App;
