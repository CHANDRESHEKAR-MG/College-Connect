export type Theme = 'light' | 'dark';

export default function ThemeToggle({
  theme,
  onToggle,
}: {
  theme: Theme;
  onToggle: () => void;
}) {
  const nextTheme = theme === 'light' ? 'dark' : 'light';
  return (
    <button
      aria-label={`Switch to ${nextTheme} mode`}
      className="theme-toggle"
      onClick={onToggle}
      title={`Switch to ${nextTheme} mode`}
      type="button"
    >
      <span aria-hidden="true" className="theme-toggle-icon">{theme === 'light' ? '☾' : '☼'}</span>
      <span className="theme-toggle-label">{nextTheme} mode</span>
    </button>
  );
}
