import { ErrorBoundary } from './components';
import { AppRouter } from './routes/AppRouter';
import { AuthProvider, RiderDataProvider, ToastProvider } from './store';

export function App() {
  return (
    <ErrorBoundary>
      <ToastProvider>
        <AuthProvider>
          <RiderDataProvider>
            <AppRouter />
          </RiderDataProvider>
        </AuthProvider>
      </ToastProvider>
    </ErrorBoundary>
  );
}

export default App;
