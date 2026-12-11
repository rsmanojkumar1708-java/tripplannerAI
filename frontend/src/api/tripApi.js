const API_BASE = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    credentials: 'same-origin',
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  });

  if (response.status === 204) return null;

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401) {
      window.dispatchEvent(new Event('auth-expired'));
    }
    const error = new Error(data?.message || data?.detail || `Request failed (${response.status})`);
    error.status = response.status;
    throw error;
  }
  return data;
}

export const tripApi = {
  createTrip: (trip) => request('/trips', {
    method: 'POST',
    body: JSON.stringify(trip),
  }),

  getTrips: () => request('/trips'),
  getTrip: (tripId) => request(`/trips/${tripId}`),
  getExpenses: (tripId) => request(`/trips/${tripId}/expenses`),
  getSummary: (tripId) => request(`/trips/${tripId}/summary`),

  addExpense: (tripId, expense) => request(`/trips/${tripId}/expenses`, {
    method: 'POST',
    body: JSON.stringify(expense),
  }),

  deleteExpense: (tripId, expenseId) => request(`/trips/${tripId}/expenses/${expenseId}`, {
    method: 'DELETE',
  }),

  chat: (messages, context) => request('/chat', {
    method: 'POST',
    body: JSON.stringify({ messages, context }),
  }),
};
