import { HttpClient, HttpErrorResponse } from "@angular/common/http"
import { Injectable, inject, signal } from "@angular/core"
import { firstValueFrom } from "rxjs"
import type { Database } from "../models"
import { iso } from "../utils/date.utils"

import { UiService } from "./ui.service"

const api = "/biblioteca-backend/portal"
const empty: Database = {
  books: [], authors: [], copies: [], accounts: [], requests: [], loans: [], circles: [],
  enrollments: [], reviews: [], genres: [], favorites: {}, countries: [], conditions: [], roles: [], loanStates: [], participations: [], credits: [], userId: null,
}

type Feedback = { ok: boolean; message: string }

@Injectable({ providedIn: "root" })
export class DatabaseStore {
  private http = inject(HttpClient)
  private ui = inject(UiService)
  readonly db = signal<Database>(empty)
  readonly today = iso()
  readonly loading = signal(false)
  readonly unavailable = signal(false)
  readonly feedback = signal<Feedback | null>(null)
  readonly lastWrite = signal<Feedback | null>(null)
  readonly busy = signal(false)
  private revision = 0

  private failure(error: unknown) {
    if (!(error instanceof HttpErrorResponse) || !error.status) return "Sin respuesta HTTP. Revisa tu conexión y vuelve a intentar."
    const detail = error.error?.error
    return `HTTP ${error.status} · ${typeof detail === "string" ? detail : "No se pudo completar la operación."}`
  }

  async load(announce = true, params: Record<string, string> = {}) {
    const revision = ++this.revision
    this.loading.set(true)
    try {
      const response = await firstValueFrom(this.http.get<Database>(api + "/biblioteca", {
        observe: "response", params,
      }))
      if (revision !== this.revision) return
      if (!response.body || !Array.isArray(response.body.books)) throw new Error("Formato inesperado")
      this.db.set(response.body)
      this.unavailable.set(false)
      if (announce) this.feedback.set({ ok: true, message: `HTTP ${response.status} · Consulta completada` })
    } catch (error) {
      if (revision !== this.revision) return
      this.db.set(empty)
      this.unavailable.set(true)
      this.feedback.set({ ok: false, message: this.failure(error) })
    } finally {
      if (revision === this.revision) this.loading.set(false)
    }
  }

  async send<T = unknown>(method: "POST" | "PUT" | "DELETE", path: string, body: object = {}) {
    if (this.busy()) return { ok: false, message: "Hay una operación en curso." }
    this.busy.set(true)
    try {
      const response = await firstValueFrom(this.http.request<T>(method, api + "/" + path, {
        body, observe: "response", headers: { "X-Biblioteca": "web", "Content-Type": "application/json" },
      }))
      const message = `HTTP ${response.status} · ${method} /${path}`
      this.lastWrite.set({ ok: true, message })
      await this.load(false)
      return { ok: true, body: response.body, message }
    } catch (error) {
      const message = this.failure(error)
      if (error instanceof HttpErrorResponse && error.status === 401 && path !== "sesion") await this.load(false)
      this.lastWrite.set({ ok: false, message })
      this.ui.notify(message, "error")
      return { ok: false, message }
    } finally {
      this.busy.set(false)
    }
  }
}
