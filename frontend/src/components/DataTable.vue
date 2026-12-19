<template>
  <table>
    <thead>
      <tr>
        <th v-if="selectable"><input type="checkbox" :checked="rows.length > 0 && modelValue.length === rows.length" @change="toggleAll" /></th>
        <th v-for="c in columns" :key="c.key">{{ c.label }}</th>
        <th v-if="$slots.actions">操作</th>
      </tr>
    </thead>
    <tbody>
      <tr v-for="row in rows" :key="row.id">
        <td v-if="selectable"><input type="checkbox" :value="row.id" :checked="modelValue.includes(row.id)" @change="toggle(row.id)" /></td>
        <td v-for="c in columns" :key="c.key">
          <slot :name="'cell-' + c.key" :row="row">{{ cell(row, c) }}</slot>
        </td>
        <td v-if="$slots.actions"><slot name="actions" :row="row" /></td>
      </tr>
      <tr v-if="!rows.length"><td :colspan="columns.length + 3" class="muted">暂无数据</td></tr>
    </tbody>
  </table>
  <p class="muted">共 {{ rows.length }} 条</p>
</template>

<script setup>
import { fmt, statusText } from './table'
const props = defineProps({
  rows: { type: Array, default: () => [] },
  columns: { type: Array, default: () => [] },
  selectable: Boolean,
  modelValue: { type: Array, default: () => [] }
})
const emit = defineEmits(['update:modelValue'])
function cell(row, c) {
  const v = c.get ? c.get(row) : row[c.key]
  if (c.status) return statusText(v)
  return fmt(v)
}
function toggle(id) {
  emit('update:modelValue', props.modelValue.includes(id) ? props.modelValue.filter(x => x !== id) : [...props.modelValue, id])
}
function toggleAll(e) {
  emit('update:modelValue', e.target.checked ? props.rows.map(r => r.id) : [])
}
</script>
