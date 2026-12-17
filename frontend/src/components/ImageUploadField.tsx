import { useState, type ChangeEvent } from 'react';
import { Image as ImageIcon, Upload } from 'lucide-react';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { mediaService } from '../services/mediaService';
import { parseApiError } from '../utils/errorParser';
import { resolveMediaUrl } from '../utils/formatters';

interface ImageUploadFieldProps {
  label: string;
  folder: 'restaurants' | 'categories' | 'foods';
  value: string;
  onChange: (url: string) => void;
  id: string;
}

export function ImageUploadField({
  label,
  folder,
  value,
  onChange,
  id,
}: ImageUploadFieldProps) {
  const { apiBaseUrl } = usePlatformConfig();
  const [isUploading, setIsUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);

  const previewUrl = resolveMediaUrl(value, apiBaseUrl);

  const handleFileSelect = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    const allowedTypes = ['image/jpeg', 'image/png', 'image/webp'];
    if (!allowedTypes.includes(file.type)) {
      setUploadError('Please upload a JPG, PNG, or WebP image.');
      e.target.value = '';
      return;
    }
    const maxBytes = 5 * 1024 * 1024;
    if (file.size > maxBytes) {
      setUploadError('Image file size must be 5 MB or less.');
      e.target.value = '';
      return;
    }

    setUploadError(null);
    setIsUploading(true);
    try {
      const response = await mediaService.uploadImage(folder, file);
      onChange(response.data.url);
    } catch (err) {
      setUploadError(parseApiError(err).message);
    } finally {
      setIsUploading(false);
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-2">
      <label htmlFor={id} className="block text-xs font-semibold text-slate-700">
        {label}
      </label>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <div className="h-16 w-16 shrink-0 overflow-hidden rounded-xl border border-slate-200 bg-surface-canvas flex items-center justify-center">
          {previewUrl ? (
            <img src={previewUrl} alt={label} className="h-full w-full object-cover" />
          ) : (
            <ImageIcon className="h-6 w-6 text-slate-300" aria-hidden="true" />
          )}
        </div>

        <div className="flex-1 space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
              <Upload className="h-3.5 w-3.5 text-brand-600" aria-hidden="true" />
              {isUploading ? 'Uploading...' : 'Upload Image'}
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                onChange={(e) => void handleFileSelect(e)}
                disabled={isUploading}
                className="sr-only"
              />
            </label>
            {value ? (
              <button
                type="button"
                onClick={() => onChange('')}
                className="text-xs font-semibold text-rose-600 hover:underline"
              >
                Remove
              </button>
            ) : null}
          </div>

          <input
            id={id}
            type="text"
            value={value}
            onChange={(e) => onChange(e.target.value)}
            placeholder="/api/v1/media/files/... or https://..."
            className="w-full rounded-xl border border-slate-300 px-3 py-1.5 font-mono text-xs focus:border-brand-500 focus:outline-none"
          />
          {uploadError ? <p className="text-xs text-rose-600">{uploadError}</p> : null}
        </div>
      </div>
    </div>
  );
}
