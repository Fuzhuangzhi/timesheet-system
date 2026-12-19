import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import AppLayout from './layout/AppLayout.vue'
import Login from './views/Login.vue'
import Platform from './views/Platform.vue'
import Todos from './views/Todos.vue'
import TimesheetDay from './views/TimesheetDay.vue'
import TimesheetWeek from './views/TimesheetWeek.vue'
import MyTimesheets from './views/MyTimesheets.vue'
import ChangeRequest from './views/ChangeRequest.vue'
import Approvals from './views/Approvals.vue'
import Statistics from './views/Statistics.vue'
import Reports from './views/Reports.vue'
import Dashboards from './views/Dashboards.vue'
import DashboardView from './views/DashboardView.vue'
import Users from './views/Users.vue'
import Projects from './views/Projects.vue'
import Roles from './views/Roles.vue'
import Flows from './views/Flows.vue'
import Notifications from './views/Notifications.vue'
import AuditLogs from './views/AuditLogs.vue'
import Usage from './views/Usage.vue'
import ErrorLogs from './views/ErrorLogs.vue'
import Monitor from './views/Monitor.vue'
import Storage from './views/Storage.vue'
import './style.css'
import { currentUser, isPlatform, menusOf, visibleNav } from './session'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    { path: '/platform', component: Platform },
    { path: '/dashboards/:id/view', component: DashboardView },
    {
      path: '/',
      component: AppLayout,
      children: [
        { path: '', redirect: '/todos' },
        { path: 'todos', component: Todos },
        { path: 'timesheets/day', component: TimesheetDay },
        { path: 'timesheets/week', component: TimesheetWeek },
        { path: 'my-timesheets', component: MyTimesheets },
        { path: 'my-timesheets/:id/change', component: ChangeRequest },
        { path: 'approvals', component: Approvals },
        { path: 'statistics', component: Statistics },
        { path: 'reports', component: Reports },
        { path: 'dashboards', component: Dashboards },
        { path: 'users', component: Users },
        { path: 'projects', component: Projects },
        { path: 'roles', component: Roles },
        { path: 'flows', component: Flows },
        { path: 'notifications', component: Notifications },
        { path: 'audit-logs', component: AuditLogs },
        { path: 'usage', component: Usage },
        { path: 'error-logs', component: ErrorLogs },
        { path: 'monitor', component: Monitor },
        { path: 'storage', component: Storage }
      ]
    }
  ]
})

const MENU_BY_PATH = [
  ['/todos', 'todos'],
  ['/timesheets', 'timesheets'],
  ['/my-timesheets', 'my-timesheets'],
  ['/approvals', 'approvals'],
  ['/statistics', 'statistics'],
  ['/reports', 'reports'],
  ['/dashboards', 'dashboards'],
  ['/users', 'users'],
  ['/projects', 'projects'],
  ['/roles', 'roles'],
  ['/flows', 'flows'],
  ['/notifications', 'notifications'],
  ['/audit-logs', 'audit-logs'],
  ['/usage', 'usage'],
  ['/error-logs', 'error-logs'],
  ['/monitor', 'monitor'],
  ['/storage', 'storage']
]

router.beforeEach((to) => {
  if (to.path !== '/login' && !localStorage.getItem('token')) return '/login'
  if (to.path !== '/login' && to.path !== '/platform' && isPlatform()) return '/platform'
  if (to.path === '/login' || to.path === '/platform' || isPlatform()) return
  const needed = MENU_BY_PATH.find(([path]) => to.path === path || to.path.startsWith(path + '/'))
  if (needed && !menusOf(currentUser()).has(needed[1])) {
    const first = visibleNav(currentUser())[0]?.items[0]?.path
    return first || '/login'
  }
})

createApp(App).use(router).mount('#app')
