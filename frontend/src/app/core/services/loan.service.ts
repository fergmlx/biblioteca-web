import { Injectable, computed, inject } from "@angular/core"
import type { LoanView } from "../models"
import { DatabaseStore } from "./database.store"

/** Solicitudes de préstamo, préstamos, devoluciones y renovaciones. */
@Injectable({ providedIn: "root" })
export class LoanService {
  private store = inject(DatabaseStore)

  readonly loans = computed<LoanView[]>(() =>
    this.store.db().loans.map((loan) => ({
      ...loan,
      status: loan.returned ? "Devuelto" : loan.due < this.store.today ? "Atrasado" : "En curso",
    })),
  )

  requestLoan(bookId: string) { return this.store.send("POST", "solicitudes", { bookId }) }
  cancelRequest(id: string) { return this.store.send("PUT", "solicitudes/cancelacion", { id }) }
  resolveRequest(id: string, approve: boolean, notes: string, copy?: number) {
    return this.store.send("PUT", "admin/solicitudes", { id, approve, notes, copy })
  }
  registerLoan(userId: string, bookId: string, copy: number, days: number) {
    return this.store.send("POST", "admin/prestamos", { userId, bookId, copy, days })
  }
  returnLoan(id: string) { return this.store.send("PUT", "admin/prestamos/devolucion", { id }) }
  renewLoan(id: string) { return this.store.send("PUT", "prestamos/renovacion", { id }) }
}
