import { Component, Inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

export interface ConfirmDeleteDialogData {
  title: string;
  message: string;
  /** Optional 409 conflict error message to display */
  conflictError?: string;
}

/**
 * Reusable confirmation dialog for delete operations.
 * Displays a 409 conflict error message if provided.
 */
@Component({
  selector: 'app-confirm-delete-dialog',
  standalone: true,
  imports: [CommonModule, MatDialogModule, MatButtonModule, MatIconModule],
  template: `
    <h2 mat-dialog-title>
      <mat-icon color="warn" aria-hidden="true">warning</mat-icon>
      {{ data.title }}
    </h2>
    <mat-dialog-content>
      <p>{{ data.message }}</p>
      @if (data.conflictError) {
        <div class="conflict-error" role="alert">
          <mat-icon color="warn" aria-hidden="true">error_outline</mat-icon>
          <span>{{ data.conflictError }}</span>
        </div>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button [mat-dialog-close]="false" aria-label="Annuler la suppression">
        Annuler
      </button>
      @if (!data.conflictError) {
        <button
          mat-raised-button
          color="warn"
          [mat-dialog-close]="true"
          aria-label="Confirmer la suppression"
        >
          <mat-icon>delete</mat-icon>
          Supprimer
        </button>
      }
    </mat-dialog-actions>
  `,
  styles: [`
    h2[mat-dialog-title] {
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .conflict-error {
      display: flex;
      align-items: flex-start;
      gap: 8px;
      padding: 12px;
      background: #fff3e0;
      border-left: 4px solid #f57c00;
      border-radius: 4px;
      margin-top: 12px;
      color: #e65100;
    }
    .conflict-error mat-icon {
      flex-shrink: 0;
      margin-top: 2px;
    }
    mat-dialog-actions {
      padding: 16px 24px;
    }
  `],
})
export class ConfirmDeleteDialogComponent {
  constructor(
    public dialogRef: MatDialogRef<ConfirmDeleteDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data: ConfirmDeleteDialogData
  ) {}
}
