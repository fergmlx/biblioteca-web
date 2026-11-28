import { provideHttpClient } from "@angular/common/http"
import { DatabaseStore } from "@core/services"
import { ApplicationConfig, inject, provideAppInitializer, provideZoneChangeDetection } from "@angular/core"
import { provideRouter, withComponentInputBinding } from "@angular/router"
import { routes } from "./app.routes"

export const appConfig: ApplicationConfig = {
  providers: [
    provideHttpClient(),
    provideAppInitializer(() => inject(DatabaseStore).load()),
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideRouter(routes, withComponentInputBinding()),
  ],
}
