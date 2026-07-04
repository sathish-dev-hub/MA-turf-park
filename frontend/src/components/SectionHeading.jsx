export default function SectionHeading({ eyebrow, title, subtitle, center = true }) {
  return (
    <div className={`mb-12 ${center ? 'text-center mx-auto max-w-2xl' : ''}`}>
      {eyebrow && <span className="chip mb-4">{eyebrow}</span>}
      <h2 className="font-display text-3xl sm:text-4xl lg:text-5xl font-extrabold leading-tight mt-3">
        {title}
      </h2>
      {subtitle && (
        <p className="mt-4 text-slate-500 dark:text-slate-400 text-base sm:text-lg">
          {subtitle}
        </p>
      )}
    </div>
  )
}
