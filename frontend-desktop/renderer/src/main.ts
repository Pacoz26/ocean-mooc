import { createApp } from 'vue'
import App from './App.vue'
import { createDesktopRouter } from './router'
import { loadAppInfo, restoreSession } from './store'
import './styles.css'

async function bootstrap(): Promise<void> {
  await Promise.all([restoreSession(), loadAppInfo()])
  const app = createApp(App)
  app.use(createDesktopRouter())
  app.mount('#app')
}

bootstrap()
