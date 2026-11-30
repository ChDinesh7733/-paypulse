/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        fintech: {
          dark: '#020617',
          card: '#0f172a',
          cardHover: '#1e293b',
          border: '#1e293b',
          borderHighlight: '#334155',
          accent: '#6366f1',
          accentCyan: '#06b6d4',
          success: '#10b981',
          warning: '#f59e0b',
          danger: '#f43f5e'
        }
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
        mono: ['JetBrains Mono', 'Fira Code', 'monospace']
      }
    },
  },
  plugins: [],
}
