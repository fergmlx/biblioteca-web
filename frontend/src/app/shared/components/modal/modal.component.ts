import { DatabaseStore } from "@core/services/database.store"
import { Component, ElementRef, HostListener, computed, inject, input, output } from "@angular/core"
import { IconComponent } from "@shared/components/icon/icon.component"

@Component({
  selector: "app-modal",
  imports: [IconComponent],
  host: { style: "display: contents" },
  templateUrl: "./modal.component.html",
})
export class ModalComponent {
  private element = inject(ElementRef<HTMLElement>)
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
    if (event.key !== "Escape") return
    const dialogs = document.querySelectorAll("[role=dialog]")
    if (dialogs[dialogs.length - 1] === this.element.nativeElement.querySelector("[role=dialog]")) this.closed.emit()
  }
}
