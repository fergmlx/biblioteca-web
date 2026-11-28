import { ButtonComponent } from "@shared/components/button/button.component"
import { EmptyStateComponent } from "@shared/components/empty-state/empty-state.component"
import { FieldComponent } from "@shared/components/field/field.component"
import { ModalComponent } from "@shared/components/modal/modal.component"
import { ActionsComponent } from "@features/admin/shared/components/actions/actions.component"
import { DataCardComponent } from "@features/admin/shared/components/data-card/data-card.component"
import { TableToolbarComponent } from "@features/admin/shared/components/table-toolbar/table-toolbar.component"
import { Component, inject, signal } from "@angular/core"
import { CatalogService, DatabaseStore, UiService } from "@core/services"

@Component({
  selector: "app-genres-admin",
  imports: [ButtonComponent, EmptyStateComponent, FieldComponent, ModalComponent, ActionsComponent, DataCardComponent, TableToolbarComponent],
  templateUrl: "./genres-admin.component.html",
})
export class GenresAdminComponent {
  ui = inject(UiService)
  catalog = inject(CatalogService)
  store = inject(DatabaseStore)
  modal = signal<{ id?: number; name: string } | null>(null)
  name = signal("")
  usage(name: string) {
    return this.store.db().books.filter((b) => b.genres.includes(name)).length
  }
  edit(id: number, name: string) {
    this.name.set(name)
    this.modal.set({ id, name })
  }
  async save() {
    const m = this.modal()
    if (!m) return
    const name = this.name().trim()
    if (!name) return this.ui.notify("El nombre es obligatorio", "error")
    if (!(await this.catalog.saveGenre(name, m.id)).ok) return
    this.ui.notify(m.id ? "Género renombrado" : "Género creado")
    this.modal.set(null)
  }
  async remove(id: number, name: string) {
    const ok = await this.ui.ask({
      title: "Eliminar género",
      message: `Se eliminará "${name}".`,
      confirmLabel: "Eliminar",
      tone: "danger",
    })
    if (!ok) return
    if (!(await this.catalog.deleteGenre(id)).ok) return
    this.ui.notify("Género eliminado")
  }
}
