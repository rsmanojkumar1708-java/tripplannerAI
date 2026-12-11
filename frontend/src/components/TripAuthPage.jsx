import { useState } from 'react';
import { authApi } from '../api/authApi.js';

export default function TripAuthPage({ onAuthenticated, message = '' }) {
  const [mode, setMode] = useState('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = mode === 'register'
        ? await authApi.register({ fullName, email, password })
        : await authApi.login({ email, password });
      onAuthenticated(user);
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setSubmitting(false);
    }
  }

  function changeMode(nextMode) {
    setMode(nextMode);
    setError('');
  }

  return (
    <main className="setup-shell">
      <div className="setup-brand"><span className="brand-mark">K</span><span>Kerala Compass</span></div>
      <section className="setup-card auth-card">
        <div className="setup-copy">
          <span className="eyebrow">YOUR GROUP ADVENTURE STARTS HERE</span>
          <h1>Make the most of<br />your Kerala trip.</h1>
          <p>Build a shared plan, discover places worth the detour, and keep every rupee between friends in balance.</p>
          <div className="setup-highlights">
            <span><b>01</b> Personal trip planning</span>
            <span><b>02</b> Shared expense tracking</span>
            <span><b>03</b> Kerala travel chat</span>
          </div>
        </div>
        <form className="trip-form auth-form" onSubmit={submit}>
          <div className="section-kicker">KERALA COMPASS ACCOUNT</div>
          <h2>{mode === 'register' ? 'Create your account' : 'Welcome back'}</h2>
          {message && <div className="alert-error" role="status">{message}</div>}
          {error && <div className="alert-error" role="alert">{error}</div>}
          {mode === 'register' && (
            <label className="field">
              <span>Your name</span>
              <input
                autoComplete="name"
                maxLength={120}
                value={fullName}
                onChange={(event) => setFullName(event.target.value)}
                required
              />
            </label>
          )}
          <label className="field">
            <span>Email address</span>
            <input
              autoComplete="email"
              type="email"
              maxLength={160}
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
            />
          </label>
          <label className="field">
            <span>Password{mode === 'register' && <small>At least 12 characters</small>}</span>
            <input
              autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
              type="password"
              minLength={mode === 'register' ? 12 : undefined}
              maxLength={72}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </label>
          <button type="submit" className="btn-primary" disabled={submitting}>
            {submitting ? 'Please wait…' : mode === 'register' ? 'Create account' : 'Sign in'}
            <span aria-hidden="true">→</span>
          </button>
          <p className="auth-switch">
            {mode === 'register' ? 'Already have an account?' : 'New to Kerala Compass?'}
            {' '}
            <button type="button" className="text-button" onClick={() => changeMode(mode === 'register' ? 'login' : 'register')}>
              {mode === 'register' ? 'Sign in' : 'Create one'}
            </button>
          </p>
          <p className="shared-access-note">
            Every signed-in user can view every trip and add or remove any trip’s expenses. Don’t include private or payment details.
          </p>
        </form>
      </section>
    </main>
  );
}
