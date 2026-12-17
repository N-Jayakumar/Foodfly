/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        brand: {
          50: '#fff5f0',
          100: '#ffe8dc',
          200: '#ffccb3',
          500: '#f05a28',
          600: '#d94514',
          700: '#b5340c',
          900: '#4a1808',
        },
        surface: {
          canvas: '#faf9f7',
          card: '#ffffff',
          muted: '#f3f1ed',
        },
      },
      fontFamily: {
        sans: [
          'Plus Jakarta Sans',
          'Inter',
          'system-ui',
          '-apple-system',
          'Segoe UI',
          'Roboto',
          'sans-serif',
        ],
        mono: ['JetBrains Mono', 'Fira Code', 'Consolas', 'monospace'],
      },
      boxShadow: {
        card: '0 1px 3px rgba(15, 23, 42, 0.05), 0 12px 32px -12px rgba(15, 23, 42, 0.08)',
      },
    },
  },
  plugins: [],
};
