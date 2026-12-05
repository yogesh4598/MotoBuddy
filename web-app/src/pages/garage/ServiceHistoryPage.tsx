import { useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  Download,
  Plus,
  Search,
  Sparkles,
  Trash2,
  Wrench,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Badge,
  Button,
  Card,
  DataTable,
  Input,
  Modal,
  PageHeader,
  SectionHeader,
  StatTile,
} from '../../components';
import type { DataColumn } from '../../components';
import { useDebounce } from '../../hooks';
import { ROUTE_PATHS } from '../../routes/paths';
import { useRiderData, useToast } from '../../store';
import type { MaintenanceRecord } from '../../types';
import { downloadCsvFile } from '../../utilities/exportCsv';
import { formatOdometerUnit } from '../../utilities/smartGarage';

const MAINTENANCE_CATEGORIES = [
  'Engine Oil',
  'Drive Chain',
  'Brake Pads',
  'Air Filter & Spark Plug',
  'Tyres',
  'General Service',
];

export function ServiceHistoryPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const {
    activeBike,
    maintenance,
    preferences,
    isLoading,
    addMaintenanceRecord,
    deleteMaintenanceRecord,
  } = useRiderData();
  const { showToast } = useToast();

  const [filterTab, setFilterTab] = useState<'ALL' | 'COMPLETED' | 'UPCOMING'>('ALL');
  const [searchTerm, setSearchTerm] = useState('');
  const debouncedSearch = useDebounce(searchTerm, 200);

  const [addModalOpen, setAddModalOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('Engine Oil');
  const [date, setDate] = useState(new Date().toISOString().slice(0, 10));
  const [odometerKm, setOdometerKm] = useState(String(activeBike?.odometerKm ?? 0));
  const [isCompleted, setIsCompleted] = useState(true);
  const [notes, setNotes] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [pendingDelete, setPendingDelete] = useState<MaintenanceRecord | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  useEffect(() => {
    const prefillTitle = searchParams.get('prefill');
    if (!prefillTitle) return;
    const prefillNotes = searchParams.get('notes') ?? '';
    const isUpcoming = searchParams.get('upcoming') === '1';
    const lower = `${prefillTitle} ${prefillNotes}`.toLowerCase();
    const inferredCategory = lower.includes('oil')
      ? 'Engine Oil'
      : lower.includes('chain') || lower.includes('sprocket')
        ? 'Drive Chain'
        : lower.includes('brake')
          ? 'Brake Pads'
          : lower.includes('filter') || lower.includes('plug')
            ? 'Air Filter & Spark Plug'
            : lower.includes('tyre') || lower.includes('tire')
              ? 'Tyres'
              : 'General Service';
    setTitle(prefillTitle.slice(0, 100));
    setCategory(inferredCategory);
    setNotes(prefillNotes.slice(0, 320));
    setIsCompleted(!isUpcoming);
    setOdometerKm(String(activeBike?.odometerKm ?? 0));
    setAddModalOpen(true);
    setSearchParams({}, { replace: true });
  }, [searchParams, setSearchParams, activeBike?.odometerKm]);

  const completedCount = useMemo(
    () => maintenance.filter((m) => m.isCompleted).length,
    [maintenance]
  );
  const upcomingCount = useMemo(
    () => maintenance.filter((m) => !m.isCompleted).length,
    [maintenance]
  );

  const filteredRecords = useMemo(() => {
    const q = debouncedSearch.trim().toLowerCase();
    return maintenance
      .filter((item) => {
        if (filterTab === 'COMPLETED' && !item.isCompleted) return false;
        if (filterTab === 'UPCOMING' && item.isCompleted) return false;
        if (!q) return true;
        return `${item.title} ${item.category} ${item.notes ?? ''} ${item.date}`
          .toLowerCase()
          .includes(q);
      })
      .sort((a, b) => (b.odometerKm || 0) - (a.odometerKm || 0));
  }, [maintenance, filterTab, debouncedSearch]);

  async function handleAddRecord(e: React.FormEvent) {
    e.preventDefault();
    if (!title.trim()) {
      showToast({ type: 'warning', title: 'Title required', message: 'Enter a service bill title.' });
      return;
    }
    const odo = Math.max(0, Math.round(Number(odometerKm) || 0));
    setIsSubmitting(true);
    try {
      await addMaintenanceRecord({
        title: title.trim(),
        category,
        date: date.trim() || new Date().toISOString().slice(0, 10),
        odometerKm: odo,
        notes: notes.trim() || null,
        isCompleted,
      });
      setTitle('');
      setNotes('');
      setAddModalOpen(false);
      showToast({
        type: 'success',
        title: 'Service record saved',
        message: 'Part lifespan forecasts updated automatically.',
      });
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Failed to save record',
        message: err instanceof Error ? err.message : 'Unable to reach maintenance API.',
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleConfirmDelete() {
    if (!pendingDelete?.id) return;
    setIsDeleting(true);
    try {
      await deleteMaintenanceRecord(pendingDelete.id);
      showToast({ type: 'info', title: 'Record deleted', message: pendingDelete.title });
      setPendingDelete(null);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Delete failed',
        message: err instanceof Error ? err.message : 'Could not delete record.',
      });
    } finally {
      setIsDeleting(false);
    }
  }

  const columns: DataColumn<MaintenanceRecord>[] = [
    {
      key: 'title',
      header: 'Service / Bill Item',
      render: (row) => (
        <div>
          <p className="font-semibold text-ink-primary">{row.title}</p>
          {row.notes && <p className="text-xs text-ink-muted line-clamp-1 mt-0.5">{row.notes}</p>}
        </div>
      ),
    },
    {
      key: 'category',
      header: 'Category',
      render: (row) => <Badge tone="neutral">{row.category}</Badge>,
    },
    {
      key: 'status',
      header: 'Type',
      render: (row) => (
        <Badge tone={row.isCompleted ? 'success' : 'warning'}>
          {row.isCompleted ? 'Completed Bill' : 'Upcoming Due'}
        </Badge>
      ),
    },
    {
      key: 'odometer',
      header: 'Odometer',
      align: 'right',
      render: (row) => (
        <span className="font-bold tabular-nums text-ink-primary">
          {formatOdometerUnit(row.odometerKm, preferences)}
        </span>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      render: (row) => <span className="text-xs text-ink-secondary">{row.date || '--'}</span>,
    },
    {
      key: 'actions',
      header: '',
      align: 'right',
      render: (row) => (
        <button
          type="button"
          onClick={() => setPendingDelete(row)}
          disabled={!row.id}
          aria-label={`Delete ${row.title}`}
          className="rounded-lg p-1.5 text-ink-muted hover:text-status-danger hover:bg-surface-danger transition-colors cursor-pointer disabled:opacity-40"
        >
          <Trash2 className="w-4 h-4" />
        </button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="Maintenance Logbook"
        title="Service Bills & Schedule"
        description="Log previous completed service invoices or upcoming due odometer reminders to calibrate predictive component health across Android & Web."
        actions={
          <>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Download className="w-3.5 h-3.5" />}
              onClick={() => {
                if (maintenance.length === 0) return;
                const fileName = downloadCsvFile(
                  `motobuddy-service-history-${new Date().toISOString().slice(0, 10)}.csv`,
                  ['Date', 'Title', 'Category', 'Status', 'Odometer (km)', 'Notes'],
                  maintenance.map((m) => [
                    m.date,
                    m.title,
                    m.category,
                    m.isCompleted ? 'Completed' : 'Upcoming',
                    m.odometerKm,
                    m.notes ?? '',
                  ])
                );
                showToast({ type: 'success', title: 'Service CSV exported', message: fileName });
              }}
              disabled={maintenance.length === 0}
            >
              Export CSV
            </Button>
            <Link to={`${ROUTE_PATHS.diagnostics}?tab=bill`}>
              <Button variant="cyan" size="sm" leftIcon={<Sparkles className="w-3.5 h-3.5" />}>
                AI Bill Parser
              </Button>
            </Link>
            <Button
              variant="primary"
              size="sm"
              leftIcon={<Plus className="w-3.5 h-3.5" />}
              onClick={() => {
                setOdometerKm(String(activeBike?.odometerKm ?? 0));
                setAddModalOpen(true);
              }}
            >
              Log Service Bill
            </Button>
          </>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <StatTile
          label="Total Logged Bills"
          value={String(maintenance.length)}
          helper="Synced with MySQL maintenance table"
          tone="orange"
          icon={<Wrench className="w-4 h-4" />}
        />
        <StatTile
          label="Completed History"
          value={String(completedCount)}
          helper="Anchor past part replacements"
          tone="success"
          icon={<CheckCircle2 className="w-4 h-4" />}
        />
        <StatTile
          label="Upcoming Scheduled"
          value={String(upcomingCount)}
          helper="Next due odometer targets"
          tone="warning"
          icon={<Clock className="w-4 h-4" />}
        />
      </div>

      <Card>
        <SectionHeader
          title="Workshop Records"
          action={
            <div className="flex flex-wrap items-center gap-2">
              {(['ALL', 'COMPLETED', 'UPCOMING'] as const).map((tab) => (
                <Button
                  key={tab}
                  variant={filterTab === tab ? 'primary' : 'secondary'}
                  size="sm"
                  onClick={() => setFilterTab(tab)}
                >
                  {tab === 'ALL' ? 'All' : tab === 'COMPLETED' ? 'Completed' : 'Upcoming'}
                </Button>
              ))}
            </div>
          }
        />

        <div className="mt-4 mb-4 max-w-md">
          <Input
            placeholder="Filter by title, oil, chain, workshop notes..."
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            leftIcon={<Search className="w-4 h-4" />}
          />
        </div>

        <DataTable
          columns={columns}
          data={filteredRecords}
          rowKey={(row) => row.id || `${row.title}-${row.odometerKm}-${row.date}`}
          isLoading={isLoading && maintenance.length === 0}
          emptyTitle="No service bills logged"
          emptyDescription="Add your previous periodic service invoice or upcoming due odometer reminder so MotoBuddy can forecast component wear."
          emptyAction={
            <Button variant="primary" size="sm" onClick={() => setAddModalOpen(true)}>
              Log First Service Bill
            </Button>
          }
        />
      </Card>

      {/* Log Service Modal */}
      <Modal
        isOpen={addModalOpen}
        onClose={() => setAddModalOpen(false)}
        title="Log Service Bill / Reminder"
        subtitle="Calibrates Engine Oil, Chain, Brake Pads, Air Filter, and Tyres health"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setAddModalOpen(false)}>
              Cancel
            </Button>
            <Button
              variant="primary"
              type="submit"
              form="add-maintenance-form"
              isLoading={isSubmitting}
            >
              Save Record
            </Button>
          </div>
        }
      >
        <form id="add-maintenance-form" onSubmit={handleAddRecord} className="space-y-4">
          <Input
            label="Service / Invoice Title"
            placeholder="e.g. 5000 km Periodic Oil & Filter Service"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wider text-ink-secondary mb-1.5">
                Component Category
              </label>
              <select
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full h-11 rounded-xl border border-divider bg-graphite px-3.5 text-sm text-ink-primary focus:outline-none focus:border-brand"
              >
                {MAINTENANCE_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </select>
            </div>
            <Input
              label="Odometer (km)"
              type="number"
              min={0}
              value={odometerKm}
              onChange={(e) => setOdometerKm(e.target.value)}
              required
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Service / Due Date"
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wider text-ink-secondary mb-1.5">
                Record Type
              </label>
              <div className="grid grid-cols-2 gap-2">
                <Button
                  type="button"
                  variant={isCompleted ? 'primary' : 'secondary'}
                  size="md"
                  onClick={() => setIsCompleted(true)}
                >
                  Completed
                </Button>
                <Button
                  type="button"
                  variant={!isCompleted ? 'primary' : 'secondary'}
                  size="md"
                  onClick={() => setIsCompleted(false)}
                >
                  Upcoming
                </Button>
              </div>
            </div>
          </div>

          <Input
            label="Workshop / Part Notes (optional)"
            placeholder="e.g. Motul 7100 15W50 + genuine oil filter, INR 2,150"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
        </form>
      </Modal>

      {/* Delete Confirmation Modal */}
      <Modal
        isOpen={Boolean(pendingDelete)}
        onClose={() => setPendingDelete(null)}
        title="Delete service record?"
        size="sm"
        footer={
          <div className="flex items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setPendingDelete(null)}>
              Cancel
            </Button>
            <Button variant="danger" isLoading={isDeleting} onClick={() => void handleConfirmDelete()}>
              Delete Record
            </Button>
          </div>
        }
      >
        <p className="text-sm text-ink-secondary">
          Are you sure you want to remove{' '}
          <span className="font-semibold text-ink-primary">{pendingDelete?.title}</span> from your
          maintenance history?
        </p>
      </Modal>
    </div>
  );
}
