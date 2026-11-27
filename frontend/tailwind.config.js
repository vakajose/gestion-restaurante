/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./src/**/*.{html,ts}",
  ],
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: {
        sans: ['"DM Sans"', 'sans-serif', '-apple-system', 'BlinkMacSystemFont', '"Segoe UI"', 'Roboto', 'Arial'],
      },
      borderRadius: {
        DEFAULT: '8px',
        sm: '6px',
        md: '10px',
        lg: '12px',
        xl: '14px',
      },
      boxShadow: {
        xs: 'var(--theme-shadow-sm, 0 1px 2px 0 rgba(16, 24, 40, 0.05))',
        sm: 'var(--theme-shadow-sm, 0 0.125rem 0.25rem rgba(0, 0, 0, 0.075))',
        md: 'var(--theme-shadow-md, rgba(145, 158, 171, 0.2) 0px 0px 2px 0px, rgba(145, 158, 171, 0.12) 0px 12px 24px -4px)',
        'dark-md': 'rgba(0, 0, 0, 0.35) 0px 0px 2px 0px, rgba(0, 0, 0, 0.3) 0px 12px 24px -4px',
      },
      transitionDuration: {
        'state-change': '120ms',
        'surface-enter': '200ms',
      },
      transitionTimingFunction: {
        'state-change': 'ease-out',
        'surface-enter': 'cubic-bezier(0.2, 0, 0, 1)',
      },
      colors: {
        // 60% Superficies Neutras Dinámicas (3 niveles de elevación v3.1)
        canvas: 'rgb(var(--bg-canvas-rgb, 238 242 247) / <alpha-value>)',
        surface: 'rgb(var(--bg-surface-rgb, 255 255 255) / <alpha-value>)',
        'surface-muted': 'rgb(var(--bg-surface-muted-rgb, 243 246 250) / <alpha-value>)',
        'surface-inset': 'rgb(var(--bg-surface-muted-rgb, 243 246 250) / <alpha-value>)',
        topbar: 'var(--bg-topbar, rgba(255, 255, 255, 0.92))',

        // 30% Marca Estructural Dinámica
        primary: {
          DEFAULT: 'rgb(var(--color-primary-rgb, 93 135 255) / <alpha-value>)',
          hover: 'rgb(var(--color-primary-emphasis-rgb, 74 119 245) / <alpha-value>)',
          emphasis: 'rgb(var(--color-primary-emphasis-rgb, 74 119 245) / <alpha-value>)',
          'soft-text': 'rgb(var(--color-primary-soft-text-rgb, 50 90 216) / <alpha-value>)',
        },
        lightprimary: 'rgb(var(--color-lightprimary-rgb, 236 242 255) / <alpha-value>)',
        secondary: {
          DEFAULT: 'rgb(var(--color-secondary-rgb, 73 190 255) / <alpha-value>)',
          hover: 'rgb(var(--color-secondary-emphasis-rgb, 43 168 251) / <alpha-value>)',
          emphasis: 'rgb(var(--color-secondary-emphasis-rgb, 43 168 251) / <alpha-value>)',
        },
        lightsecondary: 'rgb(var(--color-lightsecondary-rgb, 232 247 255) / <alpha-value>)',

        // 10% Acento Contrastado Dinámico (CTAs críticos y live pulse)
        accent: {
          DEFAULT: 'rgb(var(--color-accent-rgb, 234 88 12) / <alpha-value>)',
          hover: 'rgb(var(--color-accent-emphasis-rgb, 208 75 0) / <alpha-value>)',
          emphasis: 'rgb(var(--color-accent-emphasis-rgb, 208 75 0) / <alpha-value>)',
          foreground: 'rgb(var(--color-accent-foreground-rgb, 255 255 255) / <alpha-value>)',
          light: 'rgb(var(--color-lightaccent-rgb, 255 243 235) / <alpha-value>)',
          'soft-text': 'rgb(var(--color-accent-soft-text-rgb, 194 65 12) / <alpha-value>)',
        },

        // Semánticos de Estado
        success: {
          DEFAULT: '#13deb9',
          hover: '#0eb597',
          emphasis: '#0f766e',
        },
        lightsuccess: '#dcfce7',
        warning: {
          DEFAULT: '#ffae1f',
          hover: '#e6980e',
          emphasis: '#b45309',
        },
        lightwarning: '#fef3c7',
        error: {
          DEFAULT: '#fa896b',
          hover: '#e56f50',
          emphasis: '#be123c',
        },
        lighterror: '#ffe4e6',
        danger: {
          DEFAULT: '#fa896b',
          hover: '#e56f50',
          emphasis: '#be123c',
        },
        info: {
          DEFAULT: '#539bff',
          hover: '#3984ea',
          emphasis: '#0369a1',
        },
        lightinfo: '#e0f2fe',

        // Superficies, bordes y texto relativos al tema activo
        dark: 'rgb(var(--bg-canvas-rgb, 20 28 43) / <alpha-value>)',
        darkcard: 'rgb(var(--bg-surface-rgb, 30 41 59) / <alpha-value>)',
        darksurface: 'rgb(var(--bg-surface-rgb, 30 41 59) / <alpha-value>)',
        border: 'rgb(var(--border-default-rgb, 213 222 233) / <alpha-value>)',
        'border-inset': 'rgb(var(--border-inset-rgb, 226 232 240) / <alpha-value>)',
        bordergray: 'rgb(var(--border-input-rgb, 203 213 225) / <alpha-value>)',
        darkborder: 'rgb(var(--border-default-rgb, 51 65 85) / <alpha-value>)',
        link: 'rgb(var(--text-heading-rgb, 30 41 59) / <alpha-value>)',
        bodytext: 'rgb(var(--text-body-rgb, 71 85 105) / <alpha-value>)',
        darklink: 'rgb(var(--text-body-rgb, 148 163 184) / <alpha-value>)',
        lightgray: 'rgb(var(--bg-surface-muted-rgb, 243 246 250) / <alpha-value>)',
        darkgray: '#475569',

        // Compatibilidad semántica para shells
        background: {
          light: '#eef2f7',
          dark: '#141c2b',
        },
        card: {
          light: '#ffffff',
          dark: '#1e293b',
          border: '#334155',
        },
        sidebar: {
          DEFAULT: 'rgb(var(--bg-sidebar-rgb, 255 255 255) / <alpha-value>)',
          text: 'var(--sidebar-text, #475569)',
          heading: 'var(--sidebar-heading, #1e293b)',
          border: 'var(--sidebar-border, #d5dee9)',
          active: 'rgb(var(--color-primary-rgb, 93 135 255) / <alpha-value>)',
          dark: '#192334',
        },
      },
    },
  },
  plugins: [],
};
