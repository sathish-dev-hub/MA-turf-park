# React, Vite & Frontend — 100 Interview Questions & Answers

Grounded in the MA Turf Park frontend: **React 18.3 + Vite 5 + React Router 6.27 + Tailwind CSS 3.4**, plain JavaScript (JSX, no TypeScript), `lucide-react` icons and `recharts` charts, a Context-based state layer (`AuthContext`, `BookingContext`, `ThemeContext`, `ToastContext`), a custom `apiFetch`/`apiUpload` client, and a Spring Boot backend that serves the built SPA same-origin.

---

## A. React Fundamentals

### 1. What is React and what problem does it solve?
React is a declarative, component-based JavaScript library for building user interfaces. Instead of manually mutating the DOM, you describe **what** the UI should look like for a given state, and React efficiently reconciles the actual DOM to match. This makes UIs predictable and composable — the MA Turf Park app is built entirely from small components (`Navbar`, `TurfCard`, `Modal`, admin pages) assembled in `App.jsx`.

### 2. What is JSX and how is it different from HTML?
JSX is a syntax extension that lets you write HTML-like markup inside JavaScript; it compiles (via Vite's React plugin/Babel) to `React.createElement` calls. Key differences from HTML: attributes are camelCase (`className`, `onClick`), `{}` embeds JS expressions, and every element tree must have a single root (or a Fragment). JSX is not a template language — it's just sugar over function calls.

### 3. What is the Virtual DOM and how does reconciliation work?
The Virtual DOM is a lightweight in-memory tree of React elements. On a state change React builds a new tree, **diffs** it against the previous one, and applies only the minimal set of real DOM mutations. This "reconciliation" is what makes React fast despite re-rendering components conceptually on every update.

### 4. Why are `key` props important in lists?
Keys give React a stable identity for each list item so it can match elements across renders instead of re-creating them, preserving state and minimizing DOM churn. Keys must be **stable and unique among siblings** — use a domain id (booking id, event id), never the array index for dynamic lists, because index keys cause bugs when items are inserted/removed/reordered.

### 5. Functional vs class components — which does this project use?
Exclusively **functional components with hooks**. Functional components are plain functions returning JSX; state and lifecycle come from hooks (`useState`, `useEffect`, etc.). They're more concise, easier to test, and avoid `this` binding issues. Class components are legacy and appear nowhere in the MA Turf Park codebase.

### 6. What is the difference between props and state?

| Aspect | Props | State |
|---|---|---|
| Owner | Parent component | The component itself |
| Mutability | Read-only within the child | Mutable via setter (`useState`) |
| Triggers re-render | Yes (when parent passes new) | Yes (when updated) |
| Purpose | Configuration/data passed down | Local, changing data |

In this app, `TurfCard` receives a turf via props, while `Auth` holds form field values in local state.

### 7. Why must you never mutate state directly?
React relies on reference/identity changes to detect updates. Mutating an object/array in place (`user.name = 'x'`) doesn't change the reference, so React may skip the re-render. Always create a new value: `setUser(prev => ({ ...prev, name: 'x' }))` — exactly the pattern `AuthContext.updateUser` uses to merge fresh profile fields.

### 8. What is "lifting state up"?
When two sibling components need the same data, you move that state to their nearest common ancestor and pass it down via props (and callbacks up). It keeps a single source of truth. When the shared state is needed app-wide (auth, theme), the app lifts it further into a **Context** instead of prop-drilling.

### 9. What is prop drilling and how does this project avoid it?
Prop drilling is passing props through many intermediate components that don't use them, just to reach a deep child. MA Turf Park avoids it with the **Context API** — `AuthContext` exposes `user`/`token`/actions to any component via `useAuth()`, so the navbar avatar and the booking page both read auth without threading props through the tree.

### 10. What are controlled vs uncontrolled components?
A **controlled** input's value is driven by React state (`value={x} onChange={...}`); React is the single source of truth. An **uncontrolled** input keeps its own DOM state, read via a `ref`. The auth and profile forms here are controlled, which makes validation and conditional submit-button state straightforward.

### 11. What is conditional rendering? Give patterns used here.
Rendering different UI based on state. Common patterns: ternary (`isAdminArea ? <AdminShell/> : <PublicShell/>` in `App.jsx`), logical AND (`{error && <Toast/>}`), and early `return <Navigate/>` in route guards. Prefer clear ternaries/guards over deeply nested conditionals.

### 12. How do you render a list in React?
Map an array to elements with a stable `key`:
```jsx
{bookings.map((b) => (
  <BookingRow key={b.id} booking={b} />
))}
```
Empty states should be handled explicitly (`bookings.length === 0 ? <Empty/> : ...`) so the UI is never a blank screen.

### 13. What are Fragments and why use them?
`<>...</>` (or `<React.Fragment>`) groups children without adding an extra DOM node. Useful when a component must return multiple siblings but you don't want an extra `<div>` breaking your fl/grid layout — the admin shell in `App.jsx` returns `<>...<Routes/></>`.

### 14. What is the children prop?
`children` is whatever JSX a component wraps. Layout/guard components use it heavily: `RequireAuth`/`RequireAdmin` render `children` only when authorized, and `Modal`/`AuthLayout` wrap arbitrary content. This enables composition over configuration.

### 15. What does it mean that React is "declarative"?
You declare the desired UI for the current state and let React figure out the DOM operations, rather than writing imperative step-by-step DOM manipulation. This reduces bugs from out-of-sync manual updates and makes components easier to reason about and test.

### 16. What is a synthetic event?
React wraps native DOM events in a cross-browser `SyntheticEvent` with a consistent API (`e.preventDefault()`, `e.target.value`). Handlers like `onChange`/`onClick` receive it. It normalizes browser differences and integrates with React's event delegation at the root.

### 17. How does React handle forms and submission?
Bind inputs to state (controlled), and handle submit with `onSubmit` + `e.preventDefault()` to stop a full page reload, then call your API. The auth flow collects mobile/password/OTP into state and submits to `authService` functions that wrap `apiFetch`.

### 18. What is the difference between `React.createElement` and JSX?
JSX `<TurfCard turf={t}/>` compiles to `React.createElement(TurfCard, { turf: t })`. They're equivalent; JSX is just far more readable. With the modern JSX transform (used by Vite's React plugin) you don't even need to import React in every file.

### 19. What causes a component to re-render?
Its own state changing, its parent re-rendering, or a consumed Context value changing. Note that a parent re-render re-renders children by default even if their props are unchanged — which is why `React.memo`/`useMemo`/`useCallback` exist to prune unnecessary work.

### 20. How do you pass data from child to parent?
Pass a callback down as a prop; the child invokes it with data. E.g. a `BlockSlotModal` calls an `onSaved()` prop after a successful create so the parent `BlockSlots` page can refresh its list. Data flows down via props, events flow up via callbacks.

---

## B. Hooks in Depth

### 21. What are the Rules of Hooks?
(1) Only call hooks at the **top level** of a component or custom hook — never inside loops, conditions, or nested functions. (2) Only call hooks from **React functions**. These rules let React associate hook calls with the component by call order across renders; breaking them corrupts that mapping.

### 22. Explain `useState`.
`const [value, setValue] = useState(initial)` gives a state variable and its setter; calling the setter schedules a re-render. Pass a function for lazy initialization (`useState(() => readUser())` in `AuthContext`, so `localStorage` is read once), and use the updater form `setX(prev => ...)` when the next value depends on the previous.

### 23. Explain `useEffect` and its dependency array.
`useEffect(fn, deps)` runs side effects after render. With `[]` it runs once on mount; with `[a, b]` it re-runs when those change; with no array it runs after every render. `App.jsx` uses `useEffect(() => window.scrollTo(...), [location.pathname])` to scroll to top on every route change.

### 24. What is a cleanup function in `useEffect`?
Returning a function from the effect runs it before the next effect and on unmount — used to remove event listeners, clear timers, or abort fetches:
```jsx
useEffect(() => {
  const id = setInterval(tick, 1000)
  return () => clearInterval(id)
}, [])
```
Forgetting cleanup causes leaks and stale subscriptions.

### 25. What are common `useEffect` pitfalls?
Missing dependencies (stale closures), including unstable objects/functions that change every render (infinite loops), and doing work in effects that belongs in event handlers. Fix with correct deps, `useCallback`/`useMemo` for stable references, or by moving logic out of effects entirely.

### 26. Explain `useContext` and how this app uses it.
`useContext(SomeContext)` reads the nearest provider's value. MA Turf Park wraps custom hooks around it — `useAuth()` throws if used outside `AuthProvider`, which is a good defensive pattern:
```jsx
export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within AuthProvider')
  return ctx
}
```

### 27. What is `useRef` used for?
A mutable container (`ref.current`) that persists across renders **without** triggering re-renders. Two uses: referencing DOM nodes (focus an input, e.g. OTP fields) and storing mutable values (timer ids, previous values). Changing `.current` never re-renders.

### 28. What is `useMemo` and when should you use it?
`useMemo(() => compute(a), [a])` caches an expensive computed value between renders unless deps change. Use it for genuinely costly calculations or to keep a stable object/array reference passed to memoized children — not for trivial values, where it adds overhead.

### 29. What is `useCallback` and how does it relate to `useMemo`?
`useCallback(fn, deps)` memoizes a **function** identity; it's `useMemo(() => fn, deps)`. `AuthContext` wraps `login`, `logout`, `updateUser`, etc. in `useCallback` so the context value's function references stay stable, avoiding needless re-renders of consumers.

| Hook | Returns | Typical use |
|---|---|---|
| `useMemo` | Memoized value | Expensive computation, stable object |
| `useCallback` | Memoized function | Stable handler passed to children/deps |

### 30. What is `useReducer` and when is it preferable to `useState`?
`useReducer(reducer, initialState)` manages state via dispatched actions. Prefer it when state is complex or transitions are interrelated (a multi-step form/wizard), giving centralized, testable update logic. For simple independent values, `useState` is simpler.

### 31. What is a custom hook? Give an example from the project.
A function starting with `use` that composes other hooks to encapsulate reusable logic. The project has `hooks/useActiveEvents.js`, which encapsulates fetching currently-active events and exposing `{ events, loading }` so multiple components (home banner, announcements) reuse the same logic.

### 32. How do you fetch data on mount with hooks?
```jsx
useEffect(() => {
  let active = true
  eventService.listActive()
    .then((d) => active && setEvents(d))
    .catch((e) => active && setError(e))
  return () => { active = false }
}, [])
```
The `active` flag (or an `AbortController`) prevents setting state after unmount.

### 33. Why does `useState`'s setter sometimes take a function?
Because state updates can be batched/asynchronous, reading the current `value` directly may be stale. The updater form `setCount(c => c + 1)` guarantees you build on the latest committed state — important for counters, toggles, and merges like `updateUser`.

### 34. What is stale closure in hooks and how do you fix it?
When a callback captures a variable from an old render, it "sees" the old value. Fixes: include the variable in the dependency array, use the functional updater form of setters, or store the latest value in a `useRef`. This most often bites inside effects and timers.

### 35. Can you call hooks conditionally? Why or why not?
No — hooks must run in the same order every render so React can match them to the component's hook state slots. Conditionals/loops around hooks change that order and break React. Instead, put the condition **inside** the hook or split logic into separate components.

### 36. What does `useLayoutEffect` do vs `useEffect`?
`useLayoutEffect` fires synchronously after DOM mutations but **before** the browser paints — use it to measure layout or prevent visual flicker. `useEffect` runs after paint and is preferred for most side effects (data fetching, subscriptions) because it doesn't block rendering.

### 37. How do you share logic between components without HOCs/render props?
Custom hooks — the modern idiom. Extract stateful logic (`useActiveEvents`, a hypothetical `useAvailability(slug, date)`) into a hook and call it from any component. This is cleaner than higher-order components or render props and avoids wrapper nesting.

### 38. How do you debounce input in React?
Store the value in state and debounce the side effect:
```jsx
useEffect(() => {
  const id = setTimeout(() => runSearch(query), 300)
  return () => clearTimeout(id)
}, [query])
```
Useful for admin booking search so you don't hit the API on every keystroke.

### 39. What is the `useId` hook?
`useId()` generates a stable, unique id per component instance that's consistent across server/client — ideal for linking `<label htmlFor>` to inputs for accessibility without colliding when a component renders multiple times.

### 40. How do you avoid unnecessary re-renders?
Memoize expensive children with `React.memo`, stabilize props with `useCallback`/`useMemo`, split large components so state changes are localized, and avoid creating new object/array literals inline in props for memoized children. Measure first (React DevTools Profiler) before optimizing.

---

## C. Context & State Management

### 41. How does the Context API work?
`const Ctx = createContext(default)`, wrap the tree in `<Ctx.Provider value={...}>`, and read with `useContext(Ctx)`. Any consumer re-renders when the provider's `value` changes. It's built-in global state without an external library.

### 42. What global contexts does MA Turf Park define?
`AuthContext` (customer session), `BookingContext` (booking flow + admin session `isAdmin`), `ThemeContext` (light/dark), and `ToastContext` (transient notifications). This covers all cross-cutting UI state without Redux.

### 43. Why does this project use Context instead of Redux?
The shared state is small and mostly independent (auth, theme, toasts), so Context + hooks is sufficient, has zero dependencies, and less boilerplate. Redux/Zustand shine when you have large, highly-interconnected state with complex update logic or heavy dev-tooling needs — overkill here.

### 44. What is a downside of Context and how do you mitigate it?
Every consumer re-renders when the provider value changes, even if it only uses part of it. Mitigate by splitting into multiple focused contexts (auth vs theme vs toast — as this app does), memoizing the `value` object, and keeping frequently-changing state out of a broadly-consumed context.

### 45. Walk through the `AuthProvider` implementation.
It lazily initializes `token`/`user` from `localStorage`, derives `isAuthenticated = !!token`, and exposes `useCallback`-wrapped actions. `applyAuth(res)` stores `res.accessToken`/`res.user` in state and `localStorage`; `logout` clears both; `updateUser(partial)` merges profile fields and re-persists. The value object is provided to consumers via `AuthContext.Provider`.

### 46. How does auth state survive a page refresh?
State is initialized from `localStorage` on first render (`useState(() => readStored(TOKEN_KEY))`) and `persistSession` writes back on every auth change. So a hard refresh rehydrates `token`/`user` from storage and the user stays logged in until logout or token expiry.

### 47. Why does this app store admin and customer tokens under separate keys?
Customer token → `maturf_user_token` (managed by `AuthContext`); admin token → `ssa_admin_token` (managed in `lib/api.js`). Separate keys let an admin and a customer session coexist in one browser and prevent one flow's logout from clobbering the other's token.

### 48. Is `localStorage` a good place for JWTs? Discuss the tradeoff.
It's simple and survives refresh, but it's readable by any JS on the page, so it's vulnerable to XSS token theft. The more secure alternative is an `HttpOnly` cookie (immune to JS access) at the cost of CSRF considerations. This app accepts `localStorage` for simplicity; hardening would move to HttpOnly cookies + refresh-token rotation.

### 49. How would you implement a theme toggle with Context?
`ThemeContext` holds `theme` + `toggle`, persists to `localStorage`, and toggles a `dark` class on `<html>` so Tailwind's `dark:` variants apply. `ThemeToggle` consumes it. The provider reads the stored/preferred theme on init to avoid a flash of the wrong theme.

### 50. How do toasts work as global state?
`ToastContext` exposes something like `show(message, type)`; a provider keeps a queue in state and renders a toast container. Any component (including API error handlers) calls `useToast().show(...)`, so a backend `SLOT_UNAVAILABLE` error becomes a visible toast anywhere in the app.

---

## D. React Router v6

### 51. How is routing structured in this app?
`App.jsx` branches on `location.pathname.startsWith('/admin')`: the admin area renders its own `<Routes>` (login + a nested `/admin` route with `AdminLayout`), and the public area renders the marketing/booking `<Routes>` wrapped in Navbar/Footer chrome. This cleanly separates the two shells.

### 52. What replaced `Switch` in React Router v6?
`<Routes>` replaced `<Switch>`, and it auto-selects the single best match (no need for `exact`). Route elements are passed via the `element` prop (`element={<Home/>}`) instead of `component`/`render`.

### 53. How do nested routes and `<Outlet>` work?
A parent route renders a layout that includes `<Outlet/>`, where the matched child route renders. Here `/admin` renders `AdminLayout` (sidebar + `<Outlet/>`), and children like `dashboard`, `bookings`, `settings` render inside it. This shares chrome without repeating it per page.

### 54. What is an index route?
A default child rendered when the parent path matches exactly. `<Route index element={<Navigate to="/admin/dashboard" replace/>}/>` sends `/admin` straight to the dashboard.

### 55. How do you navigate programmatically?
`const navigate = useNavigate(); navigate('/my-bookings')`. Use it after successful login/booking. Pass `{ replace: true }` to avoid polluting history (e.g. after login you don't want Back to return to the login page).

### 56. How do you read route params and query state?
`useParams()` for path segments — `/turf/:slug` and `/events/:id` are read via `const { slug } = useParams()`. `useLocation()` exposes `pathname`, `search`, and router `state`. `useSearchParams()` handles query strings.

### 57. How are protected routes implemented here?
Guard components wrap the element:
```jsx
<Route path="/booking" element={
  <RequireAuth><Booking/></RequireAuth>
}/>
```
`RequireAuth` renders children if authenticated, else `<Navigate to="/login" replace/>`. `RequireAdmin` checks `isAdmin` and redirects to `/admin/login`, saving `state={{ from: location.pathname }}` to return after login.

### 58. How does `<Navigate>` differ from `useNavigate`?
`<Navigate to=... replace/>` is a component you render to redirect declaratively (used inside guards and index routes). `useNavigate()` returns an imperative function you call from event handlers/effects. Same underlying navigation, different trigger style.

### 59. Why use `replace` on redirects?
`replace` swaps the current history entry instead of pushing a new one, so the user can't press Back into a page they were redirected away from (e.g. the login page after a successful login, or `/admin` before the dashboard redirect).

### 60. How would you add code-splitting per route?
Wrap route elements in `React.lazy` + `<Suspense>`:
```jsx
const AdminDashboard = lazy(() => import('./pages/admin/Dashboard.jsx'))
// <Suspense fallback={<Spinner/>}><AdminDashboard/></Suspense>
```
This ships the admin bundle only when an admin actually navigates there, shrinking the initial download.

### 61. How does a full-page refresh on a client route (e.g. `/booking`) still work?
The Spring Boot backend has a `SpaForwardingController` that forwards unknown non-API paths to `index.html`, so the browser loads the SPA shell and React Router then renders the `/booking` route. Without that server fallback, a hard refresh would 404.

### 62. How do you preserve the intended destination through a login redirect?
Store it in navigation state on redirect (`<Navigate state={{ from: location.pathname }}/>`), then after login read `useLocation().state?.from` and `navigate(from)`. `RequireAdmin` does exactly this so an admin lands back on the page they wanted.

### 63. What is the difference between `<Link>` and a plain `<a>`?
`<Link to="/gallery">` performs client-side navigation (no full reload, preserving SPA state), while `<a href>` triggers a full document load. Use `<Link>`/`<NavLink>` inside the app; reserve `<a>` for external URLs (e.g. the WhatsApp `wa.me` deep link).

### 64. What does `key={location.pathname}` on `<main>` accomplish here?
Changing the `key` forces React to remount `<main>` on every route change, which replays the `page-enter` CSS animation and resets any transient DOM state per page. It's a lightweight way to get route-transition animations.

---

## E. Vite & Build

### 65. What is Vite and why use it over Create React App?

| | Vite | CRA (webpack) |
|---|---|---|
| Dev server | Native ESM, instant start | Bundles first, slower |
| HMR | Very fast, module-level | Slower on large apps |
| Prod build | Rollup (optimized) | webpack |
| Status | Actively maintained | Deprecated |

Vite serves source as native ES modules in dev (no bundling) and uses esbuild for deps, giving near-instant startup and fast HMR; it bundles with Rollup for production.

### 66. How does `import.meta.env` work in Vite?
Vite exposes env vars on `import.meta.env`. Only variables prefixed **`VITE_`** are exposed to client code (a security guard so secrets aren't leaked). The app reads `import.meta.env.VITE_API_BASE_URL` in `lib/api.js` to locate the backend.

### 67. How does `VITE_API_BASE_URL` differ between dev and prod here?
In dev it defaults to `http://localhost:8080/api/v1` (frontend on `:5173`, backend on `:8080`, hence CORS). In the Maven production build the frontend plugin sets `VITE_API_BASE_URL=/api/v1`, so the bundled SPA calls the API **relative/same-origin** with no CORS.

### 68. What does `npm run build` produce and where does it go?
`vite build` outputs an optimized, hashed bundle into `frontend/dist/` (`index.html` + `assets/index-*.js` / `index-*.css`). The Maven `maven-resources-plugin` then copies `dist/` into the backend's `static/` so Spring Boot serves it.

### 69. Why are built asset filenames hashed (e.g. `index-BX1u3DyE.js`)?
Content hashing enables **cache-busting**: browsers/CDNs can cache assets forever, and a new build produces new filenames only for changed files, so users always get the latest code without stale caches. `index.html` (unhashed) references the current hashed files.

### 70. What is HMR (Hot Module Replacement)?
In dev, Vite pushes updated modules to the browser and swaps them **without a full reload**, preserving component state where possible. This gives a tight edit-save-see loop, far faster than a full rebuild/refresh.

### 71. How is the React plugin configured in Vite?
`@vitejs/plugin-react` in `vite.config` enables JSX/Fast Refresh and the automatic JSX runtime (no `import React` needed per file). Vite config also typically sets a dev `server.port`/proxy if you want to avoid CORS by proxying `/api` to `:8080`.

### 72. What role do PostCSS and Autoprefixer play in the build?
Tailwind runs as a PostCSS plugin during the build to generate the utility CSS, and `autoprefixer` adds vendor prefixes for browser compatibility. They're wired via `postcss.config` and run automatically on `vite build`/dev.

### 73. Why does the project include `jimp` as a dev dependency?
`jimp` is a pure-JS image library used in a build/prep script (e.g. generating/optimizing image assets or thumbnails at build time). It's a `devDependency` because it's only needed during development/build tooling, not shipped to the browser.

### 74. How would you configure a Vite dev proxy to avoid CORS?
```js
// vite.config.js
server: { proxy: { '/api': 'http://localhost:8080' } }
```
Then the SPA calls `/api/...` and Vite forwards to the backend, so dev looks same-origin like prod — an alternative to the CORS `allowedOriginPatterns` approach.

### 75. What is tree-shaking and how does Vite/Rollup use it?
Tree-shaking removes unused exports from the final bundle by analyzing ES module imports. Because the app uses ESM (`import { Home } from ...`, named `lucide-react` icon imports), Rollup drops unused code, keeping the production bundle small.

---

## F. Tailwind & Styling

### 76. What is Tailwind CSS and the utility-first approach?
Tailwind provides low-level utility classes (`flex`, `p-4`, `text-lg`, `bg-emerald-600`) you compose directly in markup instead of writing custom CSS. It speeds up development, keeps styling colocated with markup, and avoids naming/dead-CSS problems. MA Turf Park styles everything this way (e.g. `min-h-screen flex flex-col`).

### 77. How does Tailwind keep the CSS bundle small?
Tailwind scans the files listed in `content` (the `tailwind.config` `content` globs over `index.html` and `src/**/*.{js,jsx}`) and generates **only the utility classes actually used**, purging the rest. This yields a tiny production stylesheet regardless of Tailwind's huge possible class set.

### 78. How is dark mode implemented with Tailwind?
Set `darkMode: 'class'` in the config, toggle a `dark` class on `<html>` (via `ThemeContext`/`ThemeToggle`), and use `dark:` variants (`bg-white dark:bg-gray-900`). This gives instant theme switching without duplicate stylesheets.

### 79. What is `@apply` and when should you use it?
`@apply` inlines utility classes into a custom CSS rule (in `index.css`), useful for repeated component patterns like `.btn-primary`. Use it sparingly — overusing `@apply` recreates the very abstraction Tailwind avoids; prefer extracting a React component for reuse.

### 80. How do you do responsive design in Tailwind?
Mobile-first breakpoint prefixes: `class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3"` applies one column by default, two at `md`, three at `lg`. Base utilities target mobile; prefixed ones layer on at larger widths.

### 81. How would you customize the theme (brand colors, fonts)?
Extend `theme.extend` in `tailwind.config` with custom colors/fonts/spacing so you can use `bg-brand`/`font-display`. Extending (vs overriding) keeps Tailwind's defaults available alongside your brand tokens.

### 82. How do you conditionally apply Tailwind classes in JSX?
Build the class string conditionally, e.g. template literals or a helper:
```jsx
<span className={`badge ${status === 'CONFIRMED' ? 'bg-green-100 text-green-700' : 'bg-amber-100 text-amber-700'}`} />
```
The reusable `ui/Badge` component centralizes this status→style mapping.

### 83. Why use `lucide-react` for icons?
`lucide-react` provides tree-shakeable React icon components (`import { Calendar } from 'lucide-react'`) that accept props like `size`/`className`, so they inherit Tailwind styling and only the imported icons ship in the bundle.

---

## G. Data, API & Cross-cutting

### 84. Walk through the project's `apiFetch` client.
It prefixes `BASE_URL` (from `VITE_API_BASE_URL`), sets `Accept: application/json` and (when a body exists) `Content-Type: application/json`, attaches a bearer token (explicit `token` wins, else the stored admin token when `auth:true`), `JSON.stringify`s the body, handles `204 No Content`, and on non-OK parses the backend's RFC 7807 error into a typed `ApiError(message, status, code)`.

### 85. Why does `apiUpload` deliberately not set `Content-Type`?
For `FormData`/multipart uploads, the browser must set `Content-Type: multipart/form-data; boundary=...` itself. If you hardcode a JSON content type, the server can't parse the parts. `apiUpload` sets only `Accept` + the bearer, letting the browser add the correct boundary — used by the admin image upload.

### 86. How does the frontend surface backend errors to the user?
Since `apiFetch` throws `ApiError` with the server's `detail` message and machine `code`, calling code catches it and shows a toast via `ToastContext`. So a backend `OTP_INVALID` or `SLOT_UNAVAILABLE` becomes a precise, human-readable toast, keeping error copy in one place (the server).

### 87. How does the app reference backend-stored images?
`mediaUrl(id)` returns `${BASE_URL}/media/${id}`; the backend streams the image bytes (stored as `bytea`) with the right content type. Components render `<img src={mediaUrl(event.posterMediaId)} />`. A `null` id yields `null` so you can conditionally render a placeholder.

### 88. How is a service layer organized on the frontend?
Under `src/services/*` (`authService`, `bookingService`, `eventService`, `galleryService`, `profileService`, etc.), each wrapping `apiFetch` for a domain. Components/contexts call these instead of `fetch` directly, centralizing endpoints and keeping components declarative.

### 89. How does the customer OTP verification screen work end-to-end?
Route `/verify-otp` renders `Auth` with `initialView="verify"`; an `OtpInput` collects 6 digits; `useAuth().verifyOtp(mobile, otp)` calls `authService`, which hits `/api/v1/auth/verify-otp`. On success the backend returns a JWT + user, `applyAuth` persists the session, and the user is navigated in — logged in immediately after verifying.

### 90. How would you show loading and error states for a data page?
Track `loading`/`error`/`data` in state, set `loading` before the fetch, then resolve/reject:
```jsx
const [state, setState] = useState({ loading: true, error: null, data: null })
useEffect(() => { svc.load().then(d => setState({loading:false,error:null,data:d}))
  .catch(e => setState({loading:false,error:e,data:null})) }, [])
```
Render a spinner, an error/toast, or the data accordingly — never a blank screen.

### 91. What is an Error Boundary and its limitation with hooks?
An Error Boundary is a component that catches render-time errors in its subtree and shows a fallback UI. It must currently be a **class component** (`componentDidCatch`/`getDerivedStateFromError`) — there's no hook equivalent. It does **not** catch errors in event handlers or async code (handle those with try/catch).

### 92. How do you prevent setting state on an unmounted component?
Use a cleanup flag or `AbortController` in the effect so async callbacks bail after unmount (see Q32). This avoids the classic "can't update state on unmounted component" warning and potential leaks when users navigate away mid-request.

### 93. What accessibility basics should this app follow?
Semantic elements (`<button>`, `<nav>`, `<main>`), `htmlFor`/`id` label associations on the auth/profile forms, `alt` text on images (turf/event posters), keyboard focus management in `Modal`, sufficient color contrast (check dark mode), and `aria-*` where semantics aren't enough.

### 94. From the browser's perspective, what is CORS and when does it apply here?
CORS is a browser policy that blocks cross-origin requests unless the server sends permissive `Access-Control-*` headers. It applies in **dev** (SPA `:5173` → API `:8080`), which is why the backend configures `allowedOriginPatterns` and `allowCredentials`. In **prod** the SPA is same-origin (served from the JAR), so CORS doesn't apply.

### 95. How does `recharts` fit into the admin dashboard?
`recharts` is a declarative React charting library; the admin `Dashboard` feeds it aggregated KPI data (bookings by status/date, revenue) from `DashboardService` to render responsive bar/line charts. Being React-native, charts re-render reactively when the data state updates.

### 96. What is the significance of `"type": "module"` in `package.json`?
It makes Node treat `.js` files as ES modules (`import`/`export`), aligning tooling/config files with Vite's ESM-based approach. It's why config and scripts use `import` syntax rather than CommonJS `require`.

### 97. How would you add global auth handling for 401 responses?
Centralize it in `apiFetch`: if `res.status === 401`, clear the stored token and redirect to login (or emit an event the `AuthProvider` listens to). This ensures an expired JWT (the backend's 8-hour tokens) consistently logs the user out everywhere instead of each page handling it.

### 98. How do the multiple context providers get composed?
In `main.jsx`, providers wrap `<App/>` (typically `<ThemeProvider><ToastProvider><AuthProvider><BookingProvider><BrowserRouter><App/></...>`). Order matters when one context depends on another; the Router must wrap components that use router hooks.

### 99. What performance wins are "free" in this stack?
Vite's hashed, tree-shaken, minified production bundle; route-level code-splitting when added via `lazy`; Tailwind's purged CSS; and same-origin static serving with long-lived cache headers. Together they keep first load small and repeat loads cache-hot.

### 100. If asked to scale/harden this frontend, what would you propose?
Move JWTs to `HttpOnly` cookies with refresh-token rotation (mitigate XSS token theft); add a data-fetching/caching layer (React Query) for dedupe, caching, and retries; centralize 401 handling and a global Error Boundary; add route-level `lazy`/`Suspense` code-splitting; add a testing stack (Vitest + React Testing Library, Playwright E2E); and consider TypeScript for type safety across the service layer.
