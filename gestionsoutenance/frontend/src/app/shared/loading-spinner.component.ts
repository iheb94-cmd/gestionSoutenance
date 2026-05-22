import { Component, input } from '@angular/core';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

/**
 * Reusable loading spinner wrapping Angular Material's MatProgressSpinner.
 *
 * Usage:
 *   <!-- Full-page overlay -->
 *   <app-loading-spinner />
 *
 *   <!-- Inline / small -->
 *   <app-loading-spinner [diameter]="20" />
 */
@Component({
  selector: 'app-loading-spinner',
  standalone: true,
  imports: [MatProgressSpinnerModule],
  templateUrl: './loading-spinner.component.html',
  styleUrl: './loading-spinner.component.css',
})
export class LoadingSpinnerComponent {
  /** Diameter of the spinner in pixels. Defaults to 40. */
  readonly diameter = input<number>(40);

  /** Stroke width of the spinner. Defaults to 4. */
  readonly strokeWidth = input<number>(4);
}
