import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import AppFormField from '../src/components/AppFormField.vue'
import AppPagination from '../src/components/AppPagination.vue'

describe('AppFormField', () => {
  it('renders label, slot input and validation error', () => {
    const wrapper = mount(AppFormField, {
      props: {
        fieldId: 'username',
        label: '用户名',
        error: '请输入用户名',
        required: true
      },
      slots: { default: '<input id="username" />' }
    })

    expect(wrapper.find('label').text()).toContain('用户名')
    expect(wrapper.find('input#username').exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').text()).toBe('请输入用户名')
  })
})

describe('AppPagination', () => {
  it('renders empty state and disables navigation', () => {
    const wrapper = mount(AppPagination, {
      props: { page: 0, size: 20, totalElements: 0, totalPages: 0 }
    })
    expect(wrapper.text()).toContain('暂无数据')
    expect(wrapper.text()).toContain('0 / 0')
    const buttons = wrapper.findAll('button')
    expect(buttons.every((button) => button.attributes('disabled') !== undefined)).toBe(true)
  })

  it('emits page changes and resets page when size changes', async () => {
    const wrapper = mount(AppPagination, {
      props: { page: 1, size: 20, totalElements: 45, totalPages: 3 }
    })

    expect(wrapper.text()).toContain('第 21-40 条，共 45 条')
    const buttons = wrapper.findAll('button')
    expect(buttons[0].attributes('disabled')).toBeUndefined()
    await buttons[0].trigger('click')
    expect(wrapper.emitted('update:page')?.[0]).toEqual([0])

    await wrapper.find('select').setValue('10')
    expect(wrapper.emitted('update:size')?.[0]).toEqual([10])
    expect(wrapper.emitted('update:page')?.[1]).toEqual([0])
  })

  it('ignores invalid custom page sizes', async () => {
    const wrapper = mount(AppPagination, {
      props: { page: 1, size: 20, totalElements: 45, totalPages: 3, pageSizes: [10, 0, 200, 20] }
    })
    const select = wrapper.find('select')
    await select.setValue('0')
    expect(wrapper.emitted('update:size')).toBeUndefined()
  })
})
