import { ChevronLeft, ChevronRight } from 'lucide-react'

export const PAGE_SIZES = [10, 50, 100, 200]

// Shared footer control for server-side paged admin tables. `page` is 0-based.
export default function Pagination({
  page,
  size,
  totalPages,
  pageSizes = PAGE_SIZES,
  onPageChange,
  onSizeChange,
}) {
  const canPrev = page > 0
  const canNext = page + 1 < totalPages

  return (
    <div className="mt-5 flex flex-wrap items-center justify-between gap-4 text-sm">
      <div className="flex items-center gap-2 text-slate-500 dark:text-slate-400">
        <span>Rows per page</span>
        <select
          value={size}
          onChange={(e) => onSizeChange(Number(e.target.value))}
          className="rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-royal-500 dark:border-white/10 dark:bg-white/5"
        >
          {pageSizes.map((n) => (
            <option key={n} value={n}>
              {n}
            </option>
          ))}
        </select>
      </div>
      <div className="flex items-center gap-3">
        <span className="text-slate-500 dark:text-slate-400">
          Page {totalPages === 0 ? 0 : page + 1} of {totalPages}
        </span>
        <button
          type="button"
          onClick={() => onPageChange(Math.max(0, page - 1))}
          disabled={!canPrev}
          className="btn-outline flex items-center gap-1 px-3 py-2 disabled:cursor-not-allowed disabled:opacity-40"
        >
          <ChevronLeft className="h-4 w-4" />
          Prev
        </button>
        <button
          type="button"
          onClick={() => onPageChange(page + 1)}
          disabled={!canNext}
          className="btn-outline flex items-center gap-1 px-3 py-2 disabled:cursor-not-allowed disabled:opacity-40"
        >
          Next
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>
    </div>
  )
}
