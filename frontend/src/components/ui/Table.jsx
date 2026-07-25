// Lightweight responsive table wrapper for admin lists. Columns is an array of
// { key, header, render?, className? }; render(row) overrides the raw cell value.
export default function Table({ columns, rows, rowKey = (r) => r.id, empty = 'No records found.', minWidth = 'min-w-[760px]' }) {
  return (
    <div className="overflow-x-auto">
      <table className={`w-full text-sm ${minWidth}`}>
        <thead>
          <tr className="border-b border-slate-200/60 text-left text-slate-500 dark:border-white/10 dark:text-slate-400">
            {columns.map((c) => (
              <th key={c.key} className={`py-3 pr-4 font-medium ${c.headerClassName || ''}`}>
                {c.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.length === 0 && (
            <tr>
              <td colSpan={columns.length} className="py-8 text-center text-slate-400">
                {empty}
              </td>
            </tr>
          )}
          {rows.map((row) => (
            <tr
              key={rowKey(row)}
              className="border-b border-slate-100 transition-colors hover:bg-royal-50/50 dark:border-white/5 dark:hover:bg-white/5"
            >
              {columns.map((c) => (
                <td key={c.key} className={`py-3 pr-4 ${c.className || ''}`}>
                  {c.render ? c.render(row) : row[c.key]}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
