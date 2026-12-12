const paths = {
  Home: 'M3 10l9-8 9 8v11h-6v-7H9v7H3Z',
  Subjects: 'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',
  Materials: 'M3 4h7l2 3h9v13H3Z M4 11h16',
  Review: 'M4 11a8 8 0 1 1 2 7M4 5v6h6M12 8v5l3 2',
  Progress: 'M4 19v-6m8 6V5m8 14V9',
  spark: 'M10 4q1 9 9 10-8 1-9 9-1-8-9-9 8-1 9-10ZM19 1v6m-3-3h6',
  pulse: 'M1 12h6l3-9 4 18 3-9h6',
  bolt: 'M14 2 4 14h7l-1 8 10-13h-7Z',
  next: 'M3 12h17m-7-7 7 7-7 7',
  done: 'M4 12l5 5L20 6',
  link: 'M10 14l4-4M9 8l3-3a5 5 0 0 1 7 7l-3 3M15 16l-3 3a5 5 0 0 1-7-7l3-3',
  case: 'M3 7h18v13H3ZM8 7V4h8v3M9 14h6m-3-3v6',
  eye: 'M1 12Q12-4 23 12 12 28 1 12ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
  source: 'M5 2h10l4 4v16H5ZM14 2v5h5M9 12h6m-6 4h4',
  add: 'M12 4v16M4 12h16',
}

type SymbolName = keyof typeof paths

export function StudioIcon({ name }: { name: SymbolName }) {
  return <svg className="studio-icon" aria-hidden="true" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
    <path d={paths[name]} />
  </svg>
}

// Decorative artwork only. Source figures are rendered by MedicalImageViewer.
export function StudioArt({ symbol }: { symbol: SymbolName | 'heart' | 'book' }) {
  return <span aria-hidden="true" className={`studio-art art-${symbol}`}>
    {symbol !== 'heart' && symbol !== 'book' && <svg viewBox="0 0 300 300">
      <g transform="rotate(-13 150 150)">
        <rect x="45" y="45" width="210" height="210" rx="65" fill="#22193b" />
        <rect x="38" y="33" width="210" height="210" rx="65" fill="#fffdf3" stroke="#22193b" strokeWidth="6" />
        <path transform="translate(64 58) scale(6.6)" d={paths[symbol]} stroke="#281e42" strokeLinecap="round"
          strokeLinejoin="round" strokeWidth="2" fill={symbol === 'bolt' ? '#d3fc62' : 'none'} />
      </g>
    </svg>}
  </span>
}
