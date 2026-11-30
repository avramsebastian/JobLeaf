import { useId } from 'react';

// Golden check shown next to the name of a job seeker who bought Premium
const PremiumBadge = ({ className = 'w-4 h-4' }) => {
  // Each badge needs its own gradient id: with one shared id every badge uses the first gradient in the page, and
  // when that badge is hidden (e.g. the desktop menu on a phone) the gold is not drawn, only the white check
  const gradientId = `premium-gold-${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`;

  return (
  <span className="inline-flex align-middle" title="Premium member">
    <svg className={`${className} drop-shadow-sm`} viewBox="0 0 24 24" role="img" aria-label="Premium member">
      <defs>
        <linearGradient id={gradientId} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor="#fde68a" />
          <stop offset="50%" stopColor="#f59e0b" />
          <stop offset="100%" stopColor="#b45309" />
        </linearGradient>
      </defs>
      {/* Seal with wavy edge, like a verified badge */}
      <path
        fill={`url(#${gradientId})`}
        d="M12 1.5l2.4 1.8 3-.3 1.1 2.8 2.8 1.1-.3 3L22.5 12l-1.8 2.4.3 3-2.8 1.1-1.1 2.8-3-.3L12 22.5l-2.4-1.8-3 .3-1.1-2.8-2.8-1.1.3-3L1.5 12l1.8-2.4-.3-3 2.8-1.1 1.1-2.8 3 .3z"
      />
      <path fill="none" stroke="#ffffff" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" d="M7.5 12.3l3 3 6-6.3" />
    </svg>
  </span>
  );
};

export default PremiumBadge;
