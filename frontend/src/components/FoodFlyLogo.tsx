import foodFlyLogoPng from '../assets/foodfly-logo.png';

type FoodFlyLogoSize = 'sm' | 'md' | 'lg';

interface FoodFlyLogoProps {
  alt?: string;
  size?: FoodFlyLogoSize;
  className?: string;
}

const SIZE_CLASSES: Record<FoodFlyLogoSize, string> = {
  sm: 'h-8 w-8 sm:h-9 sm:w-9 rounded-xl',
  md: 'h-11 w-11 sm:h-12 sm:w-12 rounded-2xl',
  lg: 'h-14 w-14 sm:h-16 sm:w-16 rounded-2xl',
};

/**
 * Renders the official FoodFly PNG emblem with locked aspect ratio (`object-contain`)
 * to prevent stretching or distortion across mobile, tablet, and desktop viewports.
 */
export function FoodFlyLogo({
  alt = 'FoodFly logo',
  size = 'md',
  className = '',
}: FoodFlyLogoProps) {
  return (
    <img
      src={foodFlyLogoPng}
      alt={alt}
      className={`aspect-square shrink-0 object-contain shadow-sm ${SIZE_CLASSES[size]} ${className}`.trim()}
    />
  );
}
