// Esquema técnico estilizado del equipo. No es un modelo 3D real: el backend no entrega geometría.
export function Engine({ hot, label, sub, risk }) {
  const c = '#2ec4ff'
  return (
    <svg viewBox="0 0 420 340" className="engine" role="img" aria-label="Esquema del equipo">
      <defs>
        <radialGradient id="glow"><stop offset="0" stopColor="#ff8a1f" stopOpacity=".9" /><stop offset="1" stopColor="#ff8a1f" stopOpacity="0" /></radialGradient>
      </defs>
      <g fill="none" stroke={c} strokeWidth="1.4" strokeLinejoin="round" opacity=".9">
        <ellipse cx="210" cy="290" rx="150" ry="26" opacity=".35" />
        <path d="M80 250 80 130 150 90 340 120 340 250 210 285z" fill="#0b2740" fillOpacity=".6" />
        <path d="M80 130 210 160 340 120M210 160 210 285M150 90 270 112" />
        <path d="M100 118 120 96 330 124 312 146z" />
        {[0, 1, 2, 3].map((i) => <rect key={i} x={118 + i * 52} y={86 + i * 7} width="26" height="30" rx="4" transform={`skewY(8)`} />)}
        <path d="M95 190c30 8 60 8 100 24M100 215c34 10 66 10 110 28" strokeDasharray="4 4" />
        <circle cx="290" cy="205" r="30" /><circle cx="290" cy="205" r="14" /><circle cx="290" cy="205" r="3" fill={c} />
        <circle cx="150" cy="215" r="18" /><circle cx="150" cy="215" r="6" />
        <path d="M290 175 250 140M150 197 180 150" opacity=".6" />
      </g>
      {hot && (
        <g>
          <circle cx="205" cy="118" r="34" fill="url(#glow)" />
          <circle cx="205" cy="118" r="6" fill="#ffb15e" stroke="#fff" strokeWidth="1.5" />
          {label && (
            <g>
              <path d="M205 118 320 50" stroke="#ff8a1f" strokeWidth="1.2" />
              <rect x="226" y="14" width="186" height="68" rx="8" fill="#2b1805" stroke="#ff8a1f" />
              <text x="238" y="35" fill="#ffb15e" fontSize="13" fontWeight="700" fontFamily="Space Grotesk, sans-serif">{label.slice(0, 24)}</text>
              <text x="238" y="54" fill="#e8f0fa" fontSize="11.5">{(sub || '').slice(0, 26)}</text>
              {risk && <text x="238" y="72" fill="#ffb3b3" fontSize="11.5">Riesgo {risk.toLowerCase()}</text>}
            </g>
          )}
        </g>
      )}
    </svg>
  )
}
