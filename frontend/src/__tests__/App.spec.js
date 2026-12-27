import { describe, it, expect } from 'vitest'

import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../App.vue'

describe('App', () => {
  it('renders the view of the current route', async () => {
    // A test router: the real one loads Keycloak, which needs a running server
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/', component: { render: () => 'Home view' } },
        { path: '/claims', component: { render: () => 'Claims view' } },
      ],
    })
    await router.push('/claims')

    const wrapper = mount(App, { global: { plugins: [router] } })

    expect(wrapper.text()).toBe('Claims view')
  })
})
