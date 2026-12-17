import { AlertCircle, CheckCircle2 } from 'lucide-react';
import type { FieldValidationError } from '../types/api';

interface FormAlertProps {
  variant: 'error' | 'success';
  message: string;
  fieldErrors?: FieldValidationError[];
}

export function FormAlert({ variant, message, fieldErrors }: FormAlertProps) {
  const isError = variant === 'error';
  return (
    <div
      role={isError ? 'alert' : 'status'}
      className={`rounded-2xl border p-4 text-sm ${
        isError
          ? 'border-rose-200 bg-rose-50 text-rose-900'
          : 'border-emerald-200 bg-emerald-50 text-emerald-900'
      }`}
    >
      <div className="flex items-start gap-2.5">
        {isError ? (
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" aria-hidden="true" />
        ) : (
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" aria-hidden="true" />
        )}
        <div className="space-y-1">
          <p className="font-medium">{message}</p>
          {fieldErrors && fieldErrors.length > 0 ? (
            <ul className="list-disc pl-4 text-xs space-y-0.5">
              {fieldErrors.map((err, idx) => (
                <li key={`${err.field}-${idx}`}>
                  <span className="font-semibold">{err.field}:</span> {err.message}
                </li>
              ))}
            </ul>
          ) : null}
        </div>
      </div>
    </div>
  );
}
