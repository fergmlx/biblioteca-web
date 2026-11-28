import { Component, inject } from "@angular/core"
import { UiService } from "@core/services"
import { ModalComponent } from "../modal/modal.component"

@Component({
  selector: "app-toast-region",
  imports: [ModalComponent],
  templateUrl: "./toast-region.component.html",
})
export class ToastRegionComponent {
  ui = inject(UiService)
  dismiss() { this.ui.toasts.update(items => items.slice(1)) }
}
