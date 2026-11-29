// The mark: a 3×3 grid of dots where one has broken out of line — the outlier.
const DOTS = []
for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) if (!(r === 0 && c === 2)) DOTS.push([9 + c * 7, 9 + r * 7])

export function LogoMark({ size = 28, className = '' }) {
  return (
    <svg className={`logo-mark ${className}`} width={size} height={size} viewBox="0 0 32 32" aria-hidden="true">
      <rect x="0.5" y="0.5" width="31" height="31" rx="9.5" className="logo-tile" />
      {DOTS.map(([x, y]) => (
        <circle key={`${x}-${y}`} cx={x} cy={y} r="1.9" className="logo-dot" />
      ))}
      <circle cx="24.5" cy="7.5" r="3.3" className="logo-outlier" />
    </svg>
  )
}

export function Logo({ size = 28 }) {
  return (
    <span className="logo">
      <LogoMark size={size} />
      <span className="logo-word">Outliers</span>
    </span>
  )
}
