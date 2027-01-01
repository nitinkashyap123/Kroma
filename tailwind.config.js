/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
      colors: {
        studio: {
          bg: 'var(--bg-base)',
          panel: 'var(--bg-panel)',
          card: 'var(--bg-card)',
          hover: 'var(--bg-hover)',
          border: 'var(--border-subtle)',
          text: 'var(--text-primary)',
          muted: 'var(--text-secondary)',
          accent: 'var(--accent)',
          accent2: 'var(--accent-2)',
          offline: '#19D3B0',
        },
      },
      boxShadow: {
        glow: '0 0 0 1px rgba(255,93,58,0.35), 0 8px 30px rgba(255,93,58,0.18)',
      },
    },
  },
  plugins: [],
};
