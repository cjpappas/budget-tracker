import { HttpContextToken, HttpErrorResponse, type HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';
import type { ProblemDetail } from './problem-detail';

export const SKIP_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const snackBar = inject(MatSnackBar);

  return next(req).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && !req.context.get(SKIP_ERROR_TOAST)) {
        snackBar.open(messageFor(err), 'Dismiss', { duration: 5000 });
      }

      return throwError(() => err);
    }),
  );
};

function messageFor(err: HttpErrorResponse): string {
  if (err.status === 0) {
    return 'Cannot reach the server';
  }

  const problem = asProblem(err.error);
  return problem?.detail ?? problem?.title ?? `Request failed (${err.status})`;
}

function asProblem(body: unknown): ProblemDetail | null {
  if (typeof body === 'string') {
    try {
      body = JSON.parse(body);
    } catch {
      return null;
    }
  }

  return body !== null && typeof body === 'object' ? (body as ProblemDetail) : null;
}
