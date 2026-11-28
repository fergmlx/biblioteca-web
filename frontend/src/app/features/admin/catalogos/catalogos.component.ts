import { Component, computed, inject, signal } from "@angular/core"
import { FormsModule } from "@angular/forms"
import { DatabaseStore, UiService } from "@core/services"
import type { Credit, Reference } from "@core/models"
import { ButtonComponent } from "@shared/components/button/button.component"

const catalogs = [
  { label: "Países", key: "countries", path: "paises" },
  { label: "Condiciones de ejemplar", key: "conditions", path: "condiciones" },
  { label: "Tipos de participación", key: "participations", path: "participaciones" },
  { label: "Roles", key: "roles", path: "" },
  { label: "Estados de préstamo", key: "loanStates", path: "" },
] as const

@Component({
  selector: "app-catalogos",
  imports: [FormsModule, ButtonComponent],
  templateUrl: "./catalogos.component.html",
})
export class CatalogosComponent {
  store = inject(DatabaseStore)
  ui = inject(UiService)
  catalogs = catalogs
  selected = signal(0)
  catalog = computed(() => catalogs[this.selected()])
  rows = computed(() => this.store.db()[this.catalog().key])
  form = signal<Reference | null>(null)
  bookId = ""
  authorId = ""
  typeId = ""
  credits = computed(() => this.store.db().credits.map(c => {
    const db = this.store.db()
    const author = db.authors.find(a => a.id === c.authorId)
    return { ...c, book: db.books.find(b => b.id === c.bookId)?.title, author: author ? author.name + " " + author.last : "",
      type: db.participations.find(t => t.id === c.typeId)?.name }
  }))
  select(index: number) { this.form.set(null); this.selected.set(index) }
  edit(row?: Reference) { this.form.set(row ? { ...row } : { id: 0, name: "", code: "", lendable: true }) }
  async save() {
    const row = this.form()
    if (!row) return
    const result = await this.store.send(row.id ? "PUT" : "POST", "admin/" + this.catalog().path, row)
    if (result.ok) this.form.set(null)
  }
  async remove(row: Reference) {
    if (await this.ui.ask({ title: "Eliminar " + row.name, message: "Se eliminará este valor del catálogo.", tone: "danger" }))
      await this.store.send("DELETE", "admin/" + this.catalog().path, { id: row.id })
  }
  async addCredit() {
    const result = await this.store.send("POST", "admin/creditos", { bookId: this.bookId, authorId: this.authorId, typeId: this.typeId })
    if (result.ok) this.authorId = ""
  }
  async removeCredit(credit: Credit) {
    if (await this.ui.ask({ title: "Quitar el crédito del libro", tone: "danger" }))
      await this.store.send("DELETE", "admin/creditos", credit)
  }
}
