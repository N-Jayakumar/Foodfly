import { useEffect, useState } from 'react';
import { UtensilsCrossed } from 'lucide-react';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { resolveMediaUrl } from '../utils/formatters';

interface FoodImageProps {
  src?: string | null;
  alt: string;
  className?: string;
  fallbackClassName?: string;
  iconClassName?: string;
}

export function FoodImage({
  src,
  alt,
  className = 'h-full w-full object-cover',
  fallbackClassName = 'flex h-full w-full items-center justify-center bg-surface-canvas text-slate-300',
  iconClassName = 'h-5 w-5',
}: FoodImageProps) {
  const { apiBaseUrl } = usePlatformConfig();
  const resolved = resolveMediaUrl(src, apiBaseUrl);
  const [broken, setBroken] = useState(false);

  useEffect(() => {
    setBroken(false);
  }, [resolved]);

  if (!resolved || broken) {
    return (
      <div className={fallbackClassName} role="img" aria-label={alt}>
        <UtensilsCrossed className={iconClassName} aria-hidden="true" />
      </div>
    );
  }

  return (
    <img
      src={resolved}
      alt={alt}
      loading="lazy"
      onError={() => setBroken(true)}
      className={className}
    />
  );
}
