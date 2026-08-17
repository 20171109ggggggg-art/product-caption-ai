# 商品文案通 Product Caption AI

輸入商品照片＋文字，用你選的 AI（Claude / GPT-4o / Gemini / Grok / DeepSeek）
自動生成蝦皮聯盟行銷用的 Reels 貼文文案。

## 功能
- 上傳商品照片（選填）＋商品名稱／賣點
- 5 家 AI 供應商任選（DeepSeek 為純文字，不讀圖）
- 4 種文案風格：種草推薦／短版俐落／提問互動／開箱實測
- 一鍵複製產出的文案
- API Key 只存在手機本地，直接呼叫各家官方 API，沒有中介伺服器

## 用 Termux 建置（手機端，跟 FB 翻譯機同一套流程）

1. 在手機建立一個新的 GitHub repository，例如 `product-caption-ai`
2. 用 Termux 執行：

```bash
git clone <你的新 repo 網址>
cd product-caption-ai
# 把這個專案的所有檔案複製進去（或直接把檔案內容貼進對應路徑）
git add .
git commit -m "init"
git push
```

3. push 上去後，到 GitHub 網頁的 Actions 分頁，等待 `Build APK` 工作跑完
4. 完成後在該次執行結果下方的 Artifacts 區塊下載 `product-caption-ai-debug`，解壓縮後就是 `app-debug.apk`
5. 手機下載這個 apk，允許安裝不明來源後點開安裝即可

## 使用前準備
打開 App 右上角「設定」，貼上你要用的 AI 供應商 API Key：
- Anthropic: https://console.anthropic.com
- OpenAI: https://platform.openai.com
- Google Gemini: https://aistudio.google.com
- xAI Grok: https://console.x.ai
- DeepSeek: https://platform.deepseek.com

只需要設定你實際會用的那一家即可，不用五家都填。
