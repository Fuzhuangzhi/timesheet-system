import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import Login from './views/Login.vue'
import Shell from './views/Shell.vue'
import './style.css'
import { token } from './api'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    { path: '/', component: Shell }
  ]
})

router.beforeEach((to) => {
  if (to.path !== '/login' && !token()) return '/login'
})

createApp(App).use(router).mount('#app')
