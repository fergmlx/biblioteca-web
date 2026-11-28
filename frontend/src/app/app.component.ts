import { DatabaseStore } from "@core/services"
import { Component, inject } from "@angular/core"
import { RouterOutlet } from "@angular/router"
import { ConfirmDialogComponent } from "@shared/components/confirm-dialog/confirm-dialog.component"
import { ToastRegionComponent } from "@shared/components/toast-region/toast-region.component"

@Component({
  selector: "app-root",
  imports: [RouterOutlet, ToastRegionComponent, ConfirmDialogComponent],
  template: `
    @if (store.feedback(); as feedback) {
      <section class="api-feedback" [class.api-error]="!feedback.ok" role="status" aria-live="polite">
        {{ feedback.message }}
      </section>
    }
    @if (store.lastWrite(); as action) {
      <div class="api-feedback" [class.api-error]="!action.ok" role="status">Última operación · {{ action.message }}</div>
    }
    @if (store.unavailable()) {
      <main class="card api-unavailable">
        <h1>No se pudo cargar la biblioteca</h1>
        <p>Vuelve a consultar los datos para continuar.</p>
        <button type="button" (click)="retry()" [disabled]="store.loading()">Reintentar</button>
        <a href="/">Volver al inicio</a> <a href="/login">Iniciar sesión</a>
      </main>
    } @else {
      <router-outlet />
    }
    <app-toast-region />
    <app-confirm-dialog />
  `,
})
export class AppComponent {
  store = inject(DatabaseStore)
  retry() { window.location.reload() }
}
