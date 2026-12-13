import type { DocumentStatus } from '../api/types'

// Record<DocumentStatus, ...> makes TypeScript check that every status has a badge.
// Write class names out in full: Tailwind only generates classes it finds written
// in your files, so a built-up name like `bg-${color}-50` works only by luck.
const BADGES: Record<DocumentStatus, { label: string; className: string }> = {
  UPLOADED: { label: 'Uploaded', className: 'bg-gray-100 text-gray-700 ring-gray-500/20' },
  PROCESSING: { label: 'Processing', className: 'bg-amber-50 text-amber-800 ring-amber-600/20' },
  READY: { label: 'Ready', className: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20' },
  FAILED: { label: 'Failed', className: 'bg-red-50 text-red-700 ring-red-600/20' },
}

type StatusBadgeProps = {
  status: DocumentStatus
}

export default function StatusBadge({ status }: StatusBadgeProps) {
  const badge = BADGES[status]

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 align-top text-xs font-medium ring-1 ring-inset ${badge.className}`}
    >
      <span
        aria-hidden="true"
        className={`size-1.5 rounded-full bg-current ${status === 'PROCESSING' ? 'motion-safe:animate-pulse' : ''}`}
      />
      {badge.label}
    </span>
  )
}
