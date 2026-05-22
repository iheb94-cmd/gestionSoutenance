import { Component, input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatIconModule } from '@angular/material/icon';

/**
 * Reusable inline error display component.
 * Renders nothing when errorMessage is null or empty.
 *
 * Usage:
 *   <app-error-message [errorMessage]="someSignal()" />
 */
@Component({
  selector: 'app-error-message',
  standalone: true,
  imports: [CommonModule, MatIconModule],
  templateUrl: './error-message.component.html',
  styleUrl: './error-message.component.css',
})
export class ErrorMessageComponent {
  /** The error text to display. Pass null or empty string to hide the component. */
  readonly errorMessage = input<string | null>(null);
}
