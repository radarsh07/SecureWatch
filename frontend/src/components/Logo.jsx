export default function Logo({ size = 28 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden="true">
      <circle cx="16" cy="16" r="12.5" fill="none" stroke="currentColor" strokeWidth="2.5" />
      <path d="M16 16 24.500 7.500" stroke="currentColor" strokeWidth="2.500" strokeLinecap="round" />
      <circle cx="16" cy="16" r="3" fill="#fbb315" />
    </svg>
  )
}
