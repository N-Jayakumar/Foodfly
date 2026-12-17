export interface FieldValidationError {
  field: string;
  message: string;
  rejectedValue?: unknown;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
  meta?: Record<string, unknown>;
}

export interface ApiErrorResponse {
  success: false;
  errorCode: string;
  message: string;
  status: number;
  path: string;
  timestamp: string;
  fieldErrors?: FieldValidationError[];
}

export interface NormalizedApiError {
  message: string;
  errorCode: string;
  status: number | null;
  isNetworkError: boolean;
  fieldErrors?: FieldValidationError[];
}
