import React, { useEffect, useMemo, useRef, useState } from 'react';
import { authApi } from './api/authApi.js';
import { tripApi } from './api/tripApi.js';
import TripAuthPage from './components/TripAuthPage.jsx';

const CATEGORIES = ['TRANSPORT', 'ACCOMMODATION', 'FOOD', 'ACTIVITIES', 'OTHER'];
const INITIAL_CHAT = [{
  role: 'assistant',
  content: 'Hey, I’m your Kerala trip buddy. Ask me for a route, places to visit, a day-by-day plan, or a budget estimate.',
}];

function formatRupees(amount) {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(Number(amount || 0));
}

function formatCategory(category) {
  return category.charAt(0) + category.slice(1).toLowerCase();
}

function todayAsInputValue() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
}

export default function App() {
  const [tripId, setTripId] = useState(() => localStorage.getItem('kerala_trip_id'));
  const [currentUser, setCurrentUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authMessage, setAuthMessage] = useState('');
  const [trip, setTrip] = useState(null);
  const [allTrips, setAllTrips] = useState([]);
  const [tripsLoading, setTripsLoading] = useState(false);
  const [expenses, setExpenses] = useState([]);
  const [summary, setSummary] = useState(null);
  const [activeTab, setActiveTab] = useState('overview');
  const [loading, setLoading] = useState(false);
  const [showTripForm, setShowTripForm] = useState(false);
  const [error, setError] = useState('');
  const [chatMessages, setChatMessages] = useState(INITIAL_CHAT);
  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);
  const [tripForm, setTripForm] = useState({
    name: 'Kerala with friends',
    originCity: '',
    startDate: todayAsInputValue(),
    days: '5',
    participants: '',
  });
  const [expenseForm, setExpenseForm] = useState({
    category: 'FOOD',
    description: '',
    paidBy: '',
    amount: '',
  });
  const chatEndRef = useRef(null);

  async function loadTrip(id) {
    return Promise.all([
      tripApi.getTrip(id),
      tripApi.getExpenses(id),
      tripApi.getSummary(id),
    ]);
  }

  async function refreshTrip(id = tripId) {
    if (!id) return;
    const [tripData, expenseData, summaryData] = await loadTrip(id);
    setTrip(tripData);
    setExpenses(expenseData);
    setSummary(summaryData);
    setExpenseForm((current) => ({
      ...current,
      paidBy: current.paidBy || tripData.participants[0] || '',
    }));
  }

  useEffect(() => {
    function handleAuthExpired() {
      setCurrentUser(null);
      setAuthMessage('Your session expired. Sign in again to continue.');
      setTrip(null);
      setExpenses([]);
      setSummary(null);
      setLoading(false);
    }

    window.addEventListener('auth-expired', handleAuthExpired);
    return () => window.removeEventListener('auth-expired', handleAuthExpired);
  }, []);

  useEffect(() => {
    let active = true;
    authApi.me()
      .then((user) => {
        if (active) setCurrentUser(user);
      })
      .catch((authError) => {
        if (active && authError.status !== 401) {
          setAuthMessage(`Could not restore your sign-in: ${authError.message}`);
        }
      })
      .finally(() => {
        if (active) setAuthLoading(false);
      });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (authLoading || !currentUser) return undefined;
    if (!tripId) {
      setTrip(null);
      setLoading(false);
      return undefined;
    }

    let active = true;
    setLoading(true);
    setError('');
    loadTrip(tripId)
      .then(([tripData, expenseData, summaryData]) => {
        if (!active) return;
        setTrip(tripData);
        setExpenses(expenseData);
        setSummary(summaryData);
        setExpenseForm((current) => ({
          ...current,
          paidBy: current.paidBy || tripData.participants[0] || '',
        }));
      })
      .catch((loadError) => {
        if (!active) return;
        if (loadError.status === 404) {
          localStorage.removeItem('kerala_trip_id');
          setTripId(null);
        } else {
          setError(loadError.message);
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, [authLoading, currentUser, tripId]);

  useEffect(() => {
    if (authLoading || !currentUser || tripId) return undefined;
    let active = true;
    setTripsLoading(true);
    tripApi.getTrips()
      .then((trips) => {
        if (active) setAllTrips(trips);
      })
      .catch((listError) => {
        if (active) setError(listError.message);
      })
      .finally(() => {
        if (active) setTripsLoading(false);
      });
    return () => { active = false; };
  }, [authLoading, currentUser, tripId]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [chatMessages, activeTab]);

  const participants = trip?.participants || [];
  const averagePerPerson = useMemo(
    () => summary?.averageShare || 0,
    [summary]
  );

  async function createTrip(event) {
    event.preventDefault();
    setError('');
    const participantNames = tripForm.participants
      .split(/[,\n]/)
      .map((name) => name.trim())
      .filter(Boolean);

    try {
      const created = await tripApi.createTrip({
        ...tripForm,
        days: Number(tripForm.days),
        participants: participantNames,
      });
      localStorage.setItem('kerala_trip_id', created.id);
      setTripId(String(created.id));
      setTrip(created);
      setAllTrips((current) => [created, ...current.filter((item) => item.id !== created.id)]);
      setChatMessages(INITIAL_CHAT);
      setShowTripForm(false);
      setLoading(true);
    } catch (createError) {
      setError(createError.message);
    }
  }

  function startNewTrip() {
    localStorage.removeItem('kerala_trip_id');
    setTripId(null);
    setTrip(null);
    setExpenses([]);
    setSummary(null);
    setChatMessages(INITIAL_CHAT);
    setTripForm((current) => ({ ...current, participants: '' }));
    setShowTripForm(true);
    setError('');
    setLoading(false);
  }

  function showAllTrips() {
    localStorage.removeItem('kerala_trip_id');
    setTripId(null);
    setTrip(null);
    setExpenses([]);
    setSummary(null);
    setShowTripForm(false);
    setError('');
  }

  function openTrip(selectedTrip) {
    localStorage.setItem('kerala_trip_id', selectedTrip.id);
    setTrip(null);
    setTripId(String(selectedTrip.id));
    setShowTripForm(false);
    setLoading(true);
    setError('');
  }

  async function logout() {
    try {
      await authApi.logout();
    } catch (logoutError) {
      setAuthMessage(`Could not complete sign-out: ${logoutError.message}`);
    } finally {
      localStorage.removeItem('kerala_trip_id');
      setTripId(null);
      setTrip(null);
      setExpenses([]);
      setSummary(null);
      setCurrentUser(null);
      setShowTripForm(false);
      setLoading(false);
    }
  }

  async function addExpense(event) {
    event.preventDefault();
    setError('');
    try {
      await tripApi.addExpense(tripId, {
        ...expenseForm,
        amount: Number(expenseForm.amount),
      });
      setExpenseForm((current) => ({ ...current, description: '', amount: '' }));
      await refreshTrip();
    } catch (expenseError) {
      setError(expenseError.message);
    }
  }

  async function removeExpense(expenseId) {
    if (!window.confirm('Remove this expense from the trip?')) return;
    setError('');
    try {
      await tripApi.deleteExpense(tripId, expenseId);
      await refreshTrip();
    } catch (deleteError) {
      setError(deleteError.message);
    }
  }

  async function sendChat(event, suggestedQuestion) {
    event?.preventDefault();
    const content = (suggestedQuestion || chatInput).trim();
    if (!content || chatLoading) return;

    const updatedMessages = [...chatMessages, { role: 'user', content }];
    setChatMessages(updatedMessages);
    setChatInput('');
    setChatLoading(true);
    setError('');
    try {
      const response = await tripApi.chat(updatedMessages.slice(-15), {
        tripName: trip.name,
        originCity: trip.originCity,
        days: trip.days,
        groupSize: participants.length,
        currentSpend: summary?.totalSpent || 0,
      });
      setChatMessages((current) => [...current, { role: 'assistant', content: response.reply }]);
    } catch (chatError) {
      setError(chatError.message);
      setChatMessages((current) => current.slice(0, -1));
      setChatInput(content);
    } finally {
      setChatLoading(false);
    }
  }

  if (authLoading) {
    return <main className="loading-screen"><span className="loader" /> Checking your account...</main>;
  }

  if (!currentUser) {
    return (
      <TripAuthPage
        message={authMessage}
        onAuthenticated={(user) => {
          setCurrentUser(user);
          setAuthMessage('');
        }}
      />
    );
  }

  if (loading) {
    return <main className="loading-screen"><span className="loader" /> Loading your trip...</main>;
  }

  if (!trip) {
    return (
      <main className="setup-shell">
        <div className="landing-top">
          <div className="setup-brand"><span className="brand-mark">K</span><span>Kerala Compass</span></div>
          <div className="account-tools">
            <span>Signed in as <strong>{currentUser.fullName}</strong></span>
            <button type="button" className="btn-quiet" onClick={logout}>Sign out</button>
          </div>
        </div>
        <section className="setup-card">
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
          {showTripForm ? (
            <div className="trip-form">
              <button type="button" className="text-button back-link" onClick={() => { setShowTripForm(false); setError(''); }}>← All shared trips</button>
              <div className="section-kicker">LET’S GET THE BASICS</div>
              <h2>Set up your trip</h2>
              <form onSubmit={createTrip}>
                <label className="field">
                  <span>Trip name</span>
                  <input value={tripForm.name} maxLength="120" onChange={(event) => setTripForm({ ...tripForm, name: event.target.value })} required />
                </label>
                <label className="field">
                  <span>Starting city</span>
                  <input value={tripForm.originCity} maxLength="120" placeholder="e.g. Bengaluru" onChange={(event) => setTripForm({ ...tripForm, originCity: event.target.value })} required />
                </label>
                <div className="field-pair">
                  <label className="field">
                    <span>Start date</span>
                    <input type="date" value={tripForm.startDate} onChange={(event) => setTripForm({ ...tripForm, startDate: event.target.value })} required />
                  </label>
                  <label className="field">
                    <span>Days</span>
                    <input type="number" min="1" max="60" value={tripForm.days} onChange={(event) => setTripForm({ ...tripForm, days: event.target.value })} required />
                  </label>
                </div>
                <label className="field">
                  <span>Friends’ names <small>Separate names with commas</small></span>
                  <textarea rows="2" value={tripForm.participants} placeholder="Asha, Rahul, Sam" onChange={(event) => setTripForm({ ...tripForm, participants: event.target.value })} required />
                </label>
                {error && <div className="alert-error" role="alert">{error}</div>}
                <button type="submit" className="btn-primary">Create our trip <span aria-hidden="true">→</span></button>
                <p className="form-note">Everyone with an account can view and update shared trip expenses.</p>
              </form>
            </div>
          ) : (
            <section className="trip-browser">
              <div className="section-kicker">WELCOME, {currentUser.fullName.toUpperCase()}</div>
              <h2>Shared trips</h2>
              <p>Everyone signed in can view every trip and add or remove any trip’s expenses.</p>
              <div className="shared-access-note">Only share information you’re comfortable making visible to all account holders.</div>
              {error && <div className="alert-error" role="alert">{error}</div>}
              <button type="button" className="btn-primary create-trip-button" onClick={() => { setShowTripForm(true); setError(''); }}>
                Create a trip <span aria-hidden="true">＋</span>
              </button>
              {tripsLoading ? (
                <div className="trip-list-loading"><span className="loader" /> Loading shared trips...</div>
              ) : allTrips.length > 0 ? (
                <div className="trip-list">
                  {allTrips.map((sharedTrip) => (
                    <button className="shared-trip-card" type="button" key={sharedTrip.id} onClick={() => openTrip(sharedTrip)}>
                      <span className="trip-card-mark">K</span>
                      <span className="shared-trip-info">
                        <strong>{sharedTrip.name}</strong>
                        <small>{sharedTrip.originCity} · {sharedTrip.days} days · {sharedTrip.participants.length} travelers</small>
                        <small>Starts {new Date(`${sharedTrip.startDate}T00:00:00`).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</small>
                      </span>
                      <span className="trip-card-arrow" aria-hidden="true">→</span>
                    </button>
                  ))}
                </div>
              ) : (
                <div className="empty-state dashboard-empty">
                  <span>🧭</span>
                  <h3>No shared trips yet</h3>
                  <p>Create one, then share this site with your friends.</p>
                </div>
              )}
            </section>
          )}
        </section>
      </main>
    );
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#overview" onClick={() => setActiveTab('overview')}>
          <span className="brand-mark">K</span>
          <span className="brand-copy"><strong>Kerala Compass</strong><small>GROUP TRIP PLANNER</small></span>
        </a>
        <div className="topbar-right">
          <span className="trip-chip"><span className="online-dot" /> Trip workspace</span>
          <button type="button" className="btn-quiet" onClick={showAllTrips}>All trips</button>
          <button type="button" className="btn-quiet" onClick={startNewTrip}>＋ New trip</button>
          <span className="signed-in-name">{currentUser.fullName}</span>
          <button type="button" className="btn-quiet" onClick={logout}>Sign out</button>
        </div>
      </header>

      <main className="workspace">
        {error && <div className="alert-error global-alert" role="alert">{error}<button type="button" aria-label="Dismiss error" onClick={() => setError('')}>×</button></div>}
        <section className="trip-heading">
          <div>
            <div className="section-kicker">YOUR NEXT ADVENTURE</div>
            <h1>{trip.name}</h1>
            <p><span aria-hidden="true">⌖</span> {trip.originCity} → Kerala <span className="heading-divider">·</span> {trip.days} days <span className="heading-divider">·</span> {participants.length} friends</p>
          </div>
          <div className="date-pill"><span>STARTING</span><strong>{new Date(`${trip.startDate}T00:00:00`).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</strong></div>
        </section>

        <nav className="tab-nav" aria-label="Trip sections">
          {[
            ['overview', 'Overview'],
            ['planner', 'AI trip planner'],
            ['expenses', 'Shared expenses'],
          ].map(([tab, label]) => (
            <button key={tab} type="button" className={activeTab === tab ? 'active' : ''} onClick={() => setActiveTab(tab)}>
              {label}
              {tab === 'expenses' && expenses.length > 0 && <span className="tab-count">{expenses.length}</span>}
            </button>
          ))}
        </nav>

        {activeTab === 'overview' && (
          <div className="content-grid">
            <div className="main-column">
              <section className="welcome-banner">
                <div className="banner-text">
                  <span className="eyebrow">GOD’S OWN COUNTRY IS CALLING</span>
                  <h2>Backwaters, hills<br />& a little bit of magic.</h2>
                  <p>Make a plan that leaves room for the unexpected.</p>
                  <button type="button" className="banner-button" onClick={() => setActiveTab('planner')}>Plan with your AI buddy <span>↗</span></button>
                </div>
                <div className="banner-art" aria-hidden="true"><span>🌴</span><span>🛶</span><span>🌿</span></div>
                <span className="banner-sun" aria-hidden="true" />
              </section>

              <section className="panel">
                <div className="panel-heading">
                  <div><div className="section-kicker">A FEW PLACES TO SPARK IDEAS</div><h2>Kerala, your way</h2></div>
                  <button type="button" className="text-button" onClick={() => setActiveTab('planner')}>Ask the planner <span>→</span></button>
                </div>
                <div className="place-grid">
                  <article className="place-card place-munnar"><span className="place-emoji">⛰️</span><div><h3>Munnar</h3><p>Tea gardens & cool mountain air</p></div><span className="place-tag">HILLS</span></article>
                  <article className="place-card place-alappuzha"><span className="place-emoji">🛶</span><div><h3>Alappuzha</h3><p>Slow days on the backwaters</p></div><span className="place-tag">WATER</span></article>
                  <article className="place-card place-kochi"><span className="place-emoji">🏛️</span><div><h3>Fort Kochi</h3><p>Street art, cafés & old-world charm</p></div><span className="place-tag">CULTURE</span></article>
                  <article className="place-card place-wayanad"><span className="place-emoji">🌳</span><div><h3>Wayanad</h3><p>Forest trails & waterfall stops</p></div><span className="place-tag">NATURE</span></article>
                </div>
                <p className="disclaimer">Travel conditions, entry fees and opening hours can change. Confirm details before heading out.</p>
              </section>
            </div>

            <aside className="side-column">
              <section className="panel budget-panel">
                <div className="section-kicker">THE GROUP WALLET</div>
                <h2>Trip spending</h2>
                <div className="spent-total">{formatRupees(summary?.totalSpent)}</div>
                <p className="muted-copy">recorded so far</p>
                <div className="budget-divider" />
                <div className="budget-line"><span>Average share per friend</span><strong>{formatRupees(averagePerPerson)}</strong></div>
                <div className="budget-line"><span>Expenses logged</span><strong>{expenses.length}</strong></div>
                <button type="button" className="outline-action" onClick={() => setActiveTab('expenses')}>Manage expenses <span>→</span></button>
              </section>

              <section className="panel friends-panel">
                <div className="panel-heading compact"><div><div className="section-kicker">THE CREW</div><h2>{participants.length} travelers</h2></div><span className="crew-icon">♧</span></div>
                <ul className="friend-list">{participants.map((person, index) => <li key={`${person}-${index}`}><span className={`avatar avatar-${index % 5}`}>{person.trim().charAt(0).toUpperCase()}</span><span>{person}</span></li>)}</ul>
              </section>

              {summary?.settlements?.length > 0 && (
                <section className="settlement-card">
                  <div className="section-kicker">QUICK SETTLE-UP</div>
                  {summary.settlements.slice(0, 2).map((settlement, index) => <p key={`${settlement.from}-${settlement.to}-${index}`}><strong>{settlement.from}</strong> pays <strong>{settlement.to}</strong> <b>{formatRupees(settlement.amount)}</b></p>)}
                  <button type="button" className="text-button" onClick={() => setActiveTab('expenses')}>See full breakdown →</button>
                </section>
              )}
            </aside>
          </div>
        )}

        {activeTab === 'planner' && (
          <section className="panel planner-panel">
            <div className="planner-intro">
              <div className="assistant-avatar">✦</div>
              <div><div className="section-kicker">YOUR KERALA TRAVEL COMPANION</div><h2>Let’s plan something unforgettable.</h2><p>Ask about places, routes, day plans, transport or estimated costs. Estimates aren’t live quotes.</p></div>
            </div>
            <div className="suggestion-row">
              {['Plan a 5-day Kerala route', 'What should we see in Munnar?', 'Estimate a group budget'].map((question) => <button key={question} type="button" onClick={(event) => sendChat(event, question)} disabled={chatLoading}>{question}</button>)}
            </div>
            <div className="chat-log" aria-live="polite">
              {chatMessages.map((message, index) => <div key={`${message.role}-${index}`} className={`chat-message ${message.role}`}><span className="message-avatar">{message.role === 'assistant' ? '✦' : 'Y'}</span><div className="message-bubble">{message.content}</div></div>)}
              {chatLoading && <div className="chat-message assistant"><span className="message-avatar">✦</span><div className="message-bubble typing"><i /><i /><i /></div></div>}
              <div ref={chatEndRef} />
            </div>
            <form className="chat-composer" onSubmit={sendChat}>
              <input value={chatInput} onChange={(event) => setChatInput(event.target.value)} placeholder="Ask your Kerala trip buddy anything..." aria-label="Message the trip planner" />
              <button type="submit" className="send-button" disabled={!chatInput.trim() || chatLoading} aria-label="Send message">↑</button>
            </form>
            <div className="chat-footnote">AI-generated estimates · Verify current prices, schedules and opening hours independently.</div>
          </section>
        )}

        {activeTab === 'expenses' && (
          <div className="expenses-layout">
            <div className="main-column">
              <section className="panel expense-form-panel">
                <div className="panel-heading"><div><div className="section-kicker">KEEP THE GROUP IN SYNC</div><h2>Add an expense</h2></div><span className="expense-icon">＋</span></div>
                <form className="expense-form" onSubmit={addExpense}>
                  <label className="field"><span>What was it for?</span><input value={expenseForm.description} maxLength="160" placeholder="e.g. Cab from airport" onChange={(event) => setExpenseForm({ ...expenseForm, description: event.target.value })} required /></label>
                  <div className="field-pair">
                    <label className="field"><span>Category</span><select value={expenseForm.category} onChange={(event) => setExpenseForm({ ...expenseForm, category: event.target.value })}>{CATEGORIES.map((category) => <option key={category} value={category}>{formatCategory(category)}</option>)}</select></label>
                    <label className="field"><span>Amount (₹)</span><input type="number" min="0.01" step="0.01" value={expenseForm.amount} placeholder="0.00" onChange={(event) => setExpenseForm({ ...expenseForm, amount: event.target.value })} required /></label>
                  </div>
                  <label className="field"><span>Paid by</span><select value={expenseForm.paidBy} onChange={(event) => setExpenseForm({ ...expenseForm, paidBy: event.target.value })}>{participants.map((person) => <option key={person} value={person}>{person}</option>)}</select></label>
                  <button className="btn-primary" type="submit">Add to group expenses <span>→</span></button>
                </form>
              </section>

              <section className="panel expense-list-panel">
                <div className="panel-heading"><div><div className="section-kicker">EVERY RUPEE, ACCOUNTED FOR</div><h2>Recent expenses</h2></div><span className="count-pill">{expenses.length} entries</span></div>
                {expenses.length === 0 ? <div className="empty-state"><span>🧾</span><h3>No expenses yet</h3><p>Add the first group expense to see who paid and how to split it.</p></div> : (
                  <ul className="expense-list">{expenses.map((expense) => <li key={expense.id}>
                    <span className={`category-icon category-${expense.category.toLowerCase()}`}>{expense.category === 'FOOD' ? '⌁' : expense.category === 'TRANSPORT' ? '↗' : expense.category === 'ACCOMMODATION' ? '⌂' : expense.category === 'ACTIVITIES' ? '✦' : '•'}</span>
                    <span className="expense-description"><strong>{expense.description}</strong><small>{expense.paidBy} paid · {formatCategory(expense.category)} · {new Date(expense.createdAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })}</small></span>
                    <strong className="expense-amount">{formatRupees(expense.amount)}</strong>
                    <button className="delete-expense" type="button" title="Remove expense" aria-label={`Remove ${expense.description}`} onClick={() => removeExpense(expense.id)}>×</button>
                  </li>)}</ul>
                )}
              </section>
            </div>

            <aside className="side-column">
              <section className="panel budget-panel">
                <div className="section-kicker">THE NUMBERS</div><h2>Group total</h2>
                <div className="spent-total">{formatRupees(summary?.totalSpent)}</div><p className="muted-copy">across {expenses.length} expenses</p>
                <div className="budget-divider" />
                {Object.entries(summary?.categoryTotals || {}).map(([category, amount]) => <div className="budget-line" key={category}><span>{formatCategory(category)}</span><strong>{formatRupees(amount)}</strong></div>)}
                <div className="budget-line average-line"><span>Average per person</span><strong>{formatRupees(averagePerPerson)}</strong></div>
              </section>
              <section className="panel balances-panel">
                <div className="section-kicker">FAIR SHARE, NO FUSS</div><h2>Who owes what</h2>
                <p className="muted-copy">Positive means they’re owed; negative means they owe.</p>
                <ul className="balance-list">{(summary?.balances || []).map((balance) => <li key={balance.participant}><span className="avatar avatar-0">{balance.participant.charAt(0).toUpperCase()}</span><span className="balance-name">{balance.participant}<small>paid {formatRupees(balance.paid)}</small></span><strong className={Number(balance.netBalance) >= 0 ? 'gets-back' : 'owes'}>{Number(balance.netBalance) === 0 ? 'Settled' : `${Number(balance.netBalance) > 0 ? '+' : '−'}${formatRupees(Math.abs(Number(balance.netBalance)))}`}</strong></li>)}</ul>
              </section>
              {summary?.settlements?.length > 0 && <section className="panel settlements-panel"><div className="section-kicker">SUGGESTED SETTLEMENTS</div><h2>Settle up simply</h2>{summary.settlements.map((settlement, index) => <div className="settlement-row" key={`${settlement.from}-${settlement.to}-${index}`}><span>{settlement.from} <small>pays</small> {settlement.to}</span><strong>{formatRupees(settlement.amount)}</strong></div>)}</section>}
            </aside>
          </div>
        )}
      </main>
      <footer className="app-footer"><span>Kerala Compass</span><span>Made for good trips & better friendships.</span></footer>
    </div>
  );
}
