import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export function NotFoundPage() {
  return (
    <div className="mx-auto max-w-lg rounded-3xl border border-slate-200 bg-white p-8 text-center shadow-card">
      <p className="font-mono text-xs font-semibold uppercase tracking-widest text-brand-600">
        404 &bull; Route Not Found
      </p>
      <h1 className="mt-2 text-2xl font-bold text-slate-900">Page Not Available</h1>
      <p className="mt-2 text-sm text-slate-600">
        The requested route does not exist on the FoodFly platform.
      </p>
      <Link
        to="/"
        className="mt-6 inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Return to System Status
      </Link>
    </div>
  );
}
