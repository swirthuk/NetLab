interface BrandMarkProps {
  size?: number;
}

export function BrandMark({ size = 34 }: BrandMarkProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 40 40"
      fill="none"
      aria-hidden="true"
      focusable="false"
    >
      <rect x="1.5" y="1.5" width="37" height="37" rx="11" fill="#142442" stroke="#35578f" />
      <path d="M12 13.5L20 20L28 13.5M20 20V28.5" stroke="#6ba7ff" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="12" cy="13.5" r="3.2" fill="#0b1326" stroke="#8bbaff" strokeWidth="1.8" />
      <circle cx="28" cy="13.5" r="3.2" fill="#0b1326" stroke="#8bbaff" strokeWidth="1.8" />
      <circle cx="20" cy="28.5" r="3.2" fill="#0b1326" stroke="#4ad598" strokeWidth="1.8" />
      <circle cx="20" cy="20" r="2.1" fill="#eef3ff" />
    </svg>
  );
}
