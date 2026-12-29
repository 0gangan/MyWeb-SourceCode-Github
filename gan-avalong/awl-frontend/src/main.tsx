import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import './index.css';

// 生产环境部署在 /avalon 子路径下（https://0gangan.cn/avalon/），
// 需要给 Router 设置 basename；本地开发走根路径。
const basename = import.meta.env.PROD ? '/avalon' : '/';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <BrowserRouter basename={basename}>
      <App />
    </BrowserRouter>
  </React.StrictMode>,
);
