export default function FacilityCard({ facility }) {
  const Icon = facility.icon
  return (
    <div className="group glass rounded-2xl p-6 text-center transition-all duration-400 hover:-translate-y-1.5 hover:shadow-neon">
      <div className="mx-auto mb-4 grid h-14 w-14 place-items-center rounded-2xl bg-gradient-to-br from-royal-600 to-sky-accent text-white shadow-neon transition-transform duration-300 group-hover:scale-110">
        <Icon className="h-7 w-7" />
      </div>
      <h4 className="font-semibold text-navy-900 dark:text-white">{facility.name}</h4>
      <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{facility.desc}</p>
    </div>
  )
}
