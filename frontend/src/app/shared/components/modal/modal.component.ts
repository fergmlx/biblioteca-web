import { DatabaseStore } from "@core/services/database.store"
import { Component, HostListener, computed, inject, input, output } from "@angular/core"
import { IconComponent } from "@shared/components/icon/icon.component"

@Component({
  selector: "app-modal",
  imports: [IconComponent],
  host: { style: "display: contents" },
  templateUrl: "./modal.component.html",
})
export class ModalComponent {
  private store = inject(DatabaseStore)
  private previous = this.store.lastWrite()
  error = computed(() => {
    const action = this.store.lastWrite()
    return action && action !== this.previous && !action.ok ? action.message : ""
  })
  title = input.required<string>()
  wide = input(false)
  admin = input(false)
  closed = output<void>()
  @HostListener("window:keydown", ["$event"])
  onKey(event: KeyboardEvent) {
    if (event.key === "Escape") this.closed.emit()
  }
}
