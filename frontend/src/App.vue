<template>
  <a-layout class="app-layout">
    <a-layout-header class="app-header">
      <div class="brand" @click="router.push('/templates')">
        <div class="brand-logo">
          <PrinterOutlined />
        </div>
        <div class="brand-text">
          <div class="brand-title">面单打印服务</div>
          <div class="brand-sub">Label Print · 可视化模板设计 + 批量 PDF</div>
        </div>
      </div>
      <a-menu
        class="app-menu"
        mode="horizontal"
        theme="dark"
        :selected-keys="[activeKey]"
        @click="onMenuClick"
      >
        <a-menu-item key="/templates">
          <FileTextOutlined />
          模板管理
        </a-menu-item>
        <a-menu-item key="/print">
          <PrinterOutlined />
          面单打印
        </a-menu-item>
      </a-menu>
      <div class="header-right">
        <a-tag color="green">Demo · 无需登录</a-tag>
      </div>
    </a-layout-header>

    <a-layout-content class="app-content">
      <router-view />
    </a-layout-content>

    <a-layout-footer class="app-footer">
      Open Source Label Print Service · Spring Boot 2.7 + Vue 3 + PDFBox + ZXing
    </a-layout-footer>
  </a-layout>
</template>

<script setup>
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { FileTextOutlined, PrinterOutlined } from '@ant-design/icons-vue';

const route = useRoute();
const router = useRouter();

const activeKey = computed(() => (route.path.startsWith('/print') ? '/print' : '/templates'));

function onMenuClick({ key }) {
  if (key !== route.path) {
    router.push(key);
  }
}
</script>
