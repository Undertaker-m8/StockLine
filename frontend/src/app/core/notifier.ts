import { HttpErrorResponse } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ApiError } from './models';

@Service()
export class Notifier {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, undefined, { duration: 3000 });
  }

  error(error: unknown): void {
    this.snackBar.open(errorMessage(error), 'Fermer', { duration: 8000 });
  }
}

/** Message of the API when there is one, otherwise a generic explanation. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as ApiError | null;
    if (body?.code === 'VALIDATION_ERROR') {
      return `Champs invalides : ${Object.keys(body.details).join(', ')}`;
    }
    if (body?.code === 'INSUFFICIENT_STOCK') {
      return `${body.message}. Disponible : ${body.details['available']}, demandé : ${body.details['requested']}`;
    }
    if (body?.message) {
      return body.message;
    }
  }
  return 'Le serveur ne répond pas, réessayez';
}
