import axios from 'axios';
import type { ApiErrorResponse, NormalizedApiError } from '../types/api';

export function parseApiError(error: unknown): NormalizedApiError {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data as Partial<ApiErrorResponse> | undefined;

    if (!error.response) {
      return {
        message:
          error.code === 'ECONNABORTED'
            ? 'Backend health check timed out. Verify Quarkus is running and reachable.'
            : 'Unable to reach the FoodFly backend API. Confirm the Quarkus server is running.',
        errorCode: error.code || 'NETWORK_ERROR',
        status: null,
        isNetworkError: true,
      };
    }

    if (responseData && typeof responseData === 'object') {
      const dataObj = responseData as Record<string, unknown>;
      const nestedData = dataObj.data as Record<string, unknown> | undefined;
      const dbError =
        nestedData &&
        typeof nestedData.database === 'object' &&
        nestedData.database !== null
          ? (nestedData.database as Record<string, unknown>).error
          : undefined;

      return {
        message:
          (typeof dbError === 'string' && dbError) ||
          (typeof dataObj.message === 'string' && dataObj.message) ||
          error.message ||
          'Backend returned an error response.',
        errorCode:
          (typeof dataObj.errorCode === 'string' && dataObj.errorCode) ||
          `HTTP_${error.response.status}`,
        status: error.response.status,
        isNetworkError: false,
        fieldErrors: Array.isArray(dataObj.fieldErrors)
          ? (dataObj.fieldErrors as ApiErrorResponse['fieldErrors'])
          : undefined,
      };
    }

    return {
      message: `Backend responded with HTTP ${error.response.status}.`,
      errorCode: `HTTP_${error.response.status}`,
      status: error.response.status,
      isNetworkError: false,
    };
  }

  if (error instanceof Error) {
    return {
      message: error.message,
      errorCode: 'UNEXPECTED_ERROR',
      status: null,
      isNetworkError: false,
    };
  }

  return {
    message: 'An unexpected error occurred while communicating with the backend.',
    errorCode: 'UNKNOWN_ERROR',
    status: null,
    isNetworkError: false,
  };
}
