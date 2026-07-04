/** @type {import('tailwindcss').Config} */
// MA Turf Park shares THARASA's design system (token structure, fonts, animations
// and utilities) but ships its own premium green stadium identity. The token
// names (`royal`, `navy`, `sky.accent`) are kept from the shared library so the
// component architecture ports 1:1 — only their colour VALUES are remapped to green.
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        // Primary brand green (was "royal" blue in the shared library).
        royal: {
          DEFAULT: '#16A34A',
          50: '#f0fdf4',
          100: '#dcfce7',
          200: '#bbf7d0',
          300: '#86efac',
          400: '#4ade80',
          500: '#22c55e',
          600: '#16a34a',
          700: '#15803d',
          800: '#166534',
          900: '#14532d',
        },
        // Deep forest base for dark surfaces + primary text.
        navy: {
          DEFAULT: '#0A1F14',
          light: '#12281b',
          800: '#12281b',
          900: '#0A1F14',
          950: '#04120A',
        },
        // Electric lime "floodlight" accent that pairs with the pitch green.
        sky: {
          accent: '#A3E635',
        },
      },
      fontFamily: {
        sans: ['Poppins', 'system-ui', 'sans-serif'],
        display: ['"Plus Jakarta Sans"', 'Poppins', 'sans-serif'],
      },
      boxShadow: {
        neon: '0 0 20px rgba(163, 230, 53, 0.45)',
        'neon-strong': '0 0 30px rgba(22, 163, 74, 0.55)',
        glass: '0 8px 32px rgba(4, 18, 10, 0.14)',
      },
      backdropBlur: {
        xs: '2px',
      },
      keyframes: {
        fadeIn: {
          '0%': { opacity: '0' },
          '100%': { opacity: '1' },
        },
        fadeUp: {
          '0%': { opacity: '0', transform: 'translateY(24px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        slowZoom: {
          '0%': { transform: 'scale(1)' },
          '100%': { transform: 'scale(1.12)' },
        },
        float: {
          '0%, 100%': { transform: 'translateY(0)' },
          '50%': { transform: 'translateY(-10px)' },
        },
        shimmer: {
          '0%': { backgroundPosition: '-200% 0' },
          '100%': { backgroundPosition: '200% 0' },
        },
      },
      animation: {
        fadeIn: 'fadeIn 0.8s ease forwards',
        fadeUp: 'fadeUp 0.7s ease forwards',
        slowZoom: 'slowZoom 8s ease-in-out infinite alternate',
        float: 'float 5s ease-in-out infinite',
        shimmer: 'shimmer 2.5s linear infinite',
      },
    },
  },
  plugins: [],
}
