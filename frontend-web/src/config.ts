import { version } from '../package.json'

export const appVersion = version

export const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080').replace(
  /\/+$/,
  ''
)

export const testDataEnabled = import.meta.env.VITE_ENABLE_TEST_DATA === 'true'
