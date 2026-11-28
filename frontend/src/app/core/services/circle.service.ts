import { Injectable, computed, inject } from "@angular/core"
import type { Circle, CircleView, Enrollment } from "../models"
import { DatabaseStore } from "./database.store"

/** Círculos de lectura e inscripciones. */
@Injectable({ providedIn: "root" })
export class CircleService {
  private store = inject(DatabaseStore)

  readonly circles = computed<CircleView[]>(() => {
    const d = this.store.db()
    return d.circles.map((circle) => {
      const enrolled =
        circle.enrolledBase + d.enrollments.filter((e) => e.circleId === circle.id && e.status !== "Cancelada").length
      return { ...circle, enrolled, seatsLeft: Math.max(circle.capacity - enrolled, 0) }
    })
  })

  enroll(circleId: string) { return this.store.send("POST", "inscripciones", { circleId }) }
  setEnrollment(id: string, status: Enrollment["status"]) {
    const path = status === "Activa" ? "admin/inscripciones" : "inscripciones/cancelacion"
    return this.store.send("PUT", path, { id })
  }
  saveCircle(circle: Partial<Circle>) { return this.store.send(circle.id ? "PUT" : "POST", "admin/circulos", circle) }
  toggleCircle(id: string) {
    return this.store.send("PUT", "admin/circulos/estado", { id, active: !this.circles().find(c => c.id === id)?.active })
  }
}
