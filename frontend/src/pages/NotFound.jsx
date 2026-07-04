import { Link } from 'react-router-dom'
import { Home } from 'lucide-react'

export default function NotFound() {
  return (
    <div className="container-max px-5 flex min-h-[80svh] flex-col items-center justify-center pt-28 text-center">
      <p className="font-display text-7xl font-extrabold text-gradient">404</p>
      <h1 className="mt-4 font-display text-2xl font-bold">Off the pitch!</h1>
      <p className="mt-2 max-w-sm text-slate-500 dark:text-slate-400">
        The page you're looking for doesn't exist or has been moved.
      </p>
      <Link to="/" className="btn-neon mt-7">
        <Home className="h-4 w-4" /> Back to Home
      </Link>
    </div>
  )
}
