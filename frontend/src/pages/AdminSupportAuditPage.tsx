import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import { adminService } from '../services/adminService';
import type { AdminAuditLogItem } from '../types/admin';
import type { AdminSupportTicketView, SupportTicketStatus } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

export function AdminSupportAuditPage() {
  const [tickets, setTickets] = useState<AdminSupportTicketView[]>([]);
  const [auditLogs, setAuditLogs] = useState<AdminAuditLogItem[]>([]);
  const [statusFilter, setStatusFilter] = useState<SupportTicketStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [notesByTicket, setNotesByTicket] = useState<Record<number, string>>({});

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [tRes, aRes] = await Promise.all([
        adminPortalService.listSupportTickets(statusFilter),
        adminService.listAuditLogs(0, 30),
      ]);
      setTickets(tRes.data);
      setAuditLogs(aRes.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const updateTicket = async (ticketId: number, status: SupportTicketStatus) => {
    setError(null);
    setFeedback(null);
    try {
      await adminPortalService.updateSupportTicket(ticketId, {
        status,
        adminNotes: notesByTicket[ticketId] || undefined,
        resolutionNotes: status === 'RESOLVED' ? notesByTicket[ticketId] || 'Resolved by admin' : undefined,
      });
      setFeedback(`Support ticket #${ticketId} updated to ${status}.`);
      await loadAll();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="space-y-6"
    >
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-600">
            Admin Governance Portal
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Support Tickets &amp; Audit Logs</h1>
        </div>
        <AdminSubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : (
        <>
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-lg font-bold text-slate-900">Customer &amp; Partner Support Requests</h2>
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value as SupportTicketStatus | '')}
                className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs"
              >
                <option value="">All Tickets</option>
                <option value="OPEN">OPEN</option>
                <option value="IN_PROGRESS">IN_PROGRESS</option>
                <option value="RESOLVED">RESOLVED</option>
                <option value="CLOSED">CLOSED</option>
              </select>
            </div>
            {tickets.length === 0 ? (
              <p className="text-sm text-slate-500">No support tickets found.</p>
            ) : (
              <div className="space-y-3">
                {tickets.map((t) => (
                  <div key={t.id} className="rounded-2xl border border-slate-200 p-4 space-y-2 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-sm font-bold text-slate-900">
                        {t.ticketNumber} · {t.subject}
                      </span>
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-bold text-slate-700">
                        {t.status} · {t.priority}
                      </span>
                    </div>
                    <p className="text-slate-600">
                      User: {t.userEmail} {t.orderNumber ? `· Order: ${t.orderNumber}` : ''}
                    </p>
                    <p className="text-slate-700">{t.description}</p>
                    <div className="flex flex-wrap items-center gap-2 pt-1">
                      <input
                        type="text"
                        placeholder="Admin / resolution notes..."
                        value={notesByTicket[t.id] ?? ''}
                        onChange={(e) => setNotesByTicket((p) => ({ ...p, [t.id]: e.target.value }))}
                        className="flex-1 min-w-[200px] rounded-xl border border-slate-200 px-3 py-1.5"
                      />
                      <button
                        type="button"
                        onClick={() => void updateTicket(t.id, 'IN_PROGRESS')}
                        className="rounded-xl border border-slate-200 px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        In Progress
                      </button>
                      <button
                        type="button"
                        onClick={() => void updateTicket(t.id, 'RESOLVED')}
                        className="rounded-xl bg-emerald-600 px-3 py-1.5 font-semibold text-white hover:bg-emerald-700"
                      >
                        Resolve
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <h2 className="text-lg font-bold text-slate-900">Administrative &amp; Security Audit Trail</h2>
            {auditLogs.length === 0 ? (
              <p className="text-sm text-slate-500">No audit events recorded.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 uppercase text-slate-500">
                      <th className="py-2 pr-3">Actor</th>
                      <th className="py-2 pr-3">Action</th>
                      <th className="py-2 pr-3">Resource</th>
                      <th className="py-2 text-right">Timestamp</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {auditLogs.map((log) => (
                      <tr key={log.id}>
                        <td className="py-2 pr-3 font-medium">
                          {log.actorUserId ? `User #${log.actorUserId}` : 'System'} ({log.actorRole || 'N/A'})
                        </td>
                        <td className="py-2 pr-3 font-bold text-slate-900">{log.action}</td>
                        <td className="py-2 pr-3 text-slate-600">
                          {log.entityType}:{log.entityId}
                        </td>
                        <td className="py-2 text-right text-slate-500">
                          {new Date(log.createdAt).toLocaleString()}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </motion.div>
  );
}
