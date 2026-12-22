import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

@Injectable({ providedIn: 'root' })
export class Notifier {
  private snackBar = inject(MatSnackBar);

  success(message: string) {
    this.snackBar.open(message, 'OK', { duration: 3000 });
  }

  /** Shows the backend's error message when available. */
  error(err: any, fallback = 'Something went wrong') {
    const message =
      err?.status === 0 ? 'Cannot reach the server. Is the backend running?' : err?.error?.message || fallback;
    this.snackBar.open(message, 'Dismiss', { duration: 6000 });
  }
}
