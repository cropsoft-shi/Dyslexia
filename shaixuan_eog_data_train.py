# -*- coding:utf-8 _*-
import os
import numpy as np
import pandas as pd
import matplotlib.pyplot as plt
import matplotlib as mpl
import joblib
import re
from scipy.signal import find_peaks
from sklearn.model_selection import train_test_split, learning_curve
from sklearn.ensemble import RandomForestClassifier
from sklearn.preprocessing import StandardScaler
from sklearn.metrics import classification_report, confusion_matrix, accuracy_score
from sklearn.metrics import ConfusionMatrixDisplay, roc_curve, auc
from sklearn.tree import plot_tree
from sklearn.model_selection import cross_val_score, StratifiedKFold
from sklearn.model_selection import GridSearchCV

# 设置中文字体
plt.rcParams['font.sans-serif'] = ['SimHei', 'Microsoft YaHei', 'SimSun', 'Arial Unicode MS']
plt.rcParams['axes.unicode_minus'] = False
mpl.rcParams['font.family'] = 'SimHei'


# 从analyze_data_with_shaixuan.py导入的函数
def read_data_file(filename):
    """从文件中读取EOG数据"""
    with open(filename, 'r') as file:
        lines = file.readlines()
    values = []
    for line in lines:
        line = line.strip()
        if line:
            match = re.match(r'U2:(\d+)', line)
            if match:
                values.append(int(match.group(1)))
    return np.array(values)

#加速度计算函数
def compute_acceleration_full(data, window_time=1.0, order=2, fs=510):
    """使用滑动窗口多项式拟合计算整段数据的加速度"""
    window_size = int(window_time * fs)
    dt = 1 / fs
    num_points = len(data)
    acceleration = []

    for i in range(num_points - window_size + 1):
        window_data = data[i:i + window_size]
        t = np.arange(window_size) * dt
        coeffs = np.polyfit(t, window_data, order)
        velocity = np.polyder(coeffs)
        acc = np.polyder(velocity)
        center_time = (window_size // 2) * dt
        acc_value = np.polyval(acc, center_time)
        acceleration.append(acc_value)

    pad_left = window_size // 2
    pad_right = num_points - pad_left - len(acceleration)
    acceleration = np.pad(acceleration, (pad_left, pad_right), mode='edge')
    return acceleration



def find_peaks_and_valleys(data, prominence=2.0, distance=10):
    """找出数据中的峰值和谷值"""
    peaks, _ = find_peaks(data, prominence=prominence, distance=distance)
    valleys, _ = find_peaks(-data, prominence=prominence, distance=distance)
    return peaks, valleys


def extract_segments(data, peaks, valleys):
    """提取波形段（从峰到谷或从谷到峰）"""
    all_points = sorted([(idx, '峰值') for idx in peaks] + [(idx, '谷值') for idx in valleys])
    segments = []
    for i in range(len(all_points) - 1):
        start_idx, start_type = all_points[i]
        end_idx, end_type = all_points[i + 1]
        if start_type != end_type:
            segment = data[start_idx:end_idx + 1]
            segment_info = {
                'segment': segment,
                'start_idx': start_idx,
                'end_idx': end_idx,
                'start_type': start_type,
                'end_type': end_type,
                'start_value': data[start_idx],
                'end_value': data[end_idx],
                'length': end_idx - start_idx + 1
            }
            segments.append(segment_info)
    return segments

# 对 avg_change_rate、std_change、avg_acceleration 三个特征加入滑动窗口计算
# 滑动窗口大小 = 1 秒（510 个点）

# 用于滑窗计算变化率和其标准差
def compute_windowed_change_features(segment, fs=510):
    window_size = fs  # 1 秒窗口
    step = fs  # 非重叠滑窗
    avg_rates = []
    std_rates = []

    for i in range(0, len(segment) - window_size + 1, step):
        window = segment[i:i + window_size]
        diffs = np.diff(window)
        avg_rates.append(np.mean(diffs))
        std_rates.append(np.std(diffs))

    if avg_rates:
        return np.mean(avg_rates), np.mean(std_rates)
    else:
        diffs = np.diff(segment)
        return np.mean(diffs), np.std(diffs)

# 新增函数：用于滑窗计算平均加速度
def compute_windowed_acceleration(segment_acc, fs=510):
    window_size = fs
    step = fs
    avg_acc_list = []

    for i in range(0, len(segment_acc) - window_size + 1, step):
        window = segment_acc[i:i + window_size]
        avg_acc_list.append(np.mean(window))

    return np.mean(avg_acc_list) if avg_acc_list else np.mean(segment_acc) if len(segment_acc) > 0 else 0
# 修改主函数：将 avg_change_rate、std_change、avg_acceleration 用滑窗替代

def calculate_segment_features(segment_info, full_acceleration):
    """使用滑动窗口优化后的特征计算函数"""
    segment = segment_info['segment']
    start_idx = segment_info['start_idx']
    end_idx = segment_info['end_idx']

    amplitude_change = segment_info['end_value'] - segment_info['start_value']
    slope = amplitude_change / segment_info['length'] if segment_info['length'] > 0 else 0
    area = np.sum(segment - np.min(segment))

    # 滑窗计算变化率相关特征
    avg_change_rate, std_change = compute_windowed_change_features(segment)

    # 线性拟合残差
    x = np.arange(len(segment))
    if len(x) > 1:
        coeffs = np.polyfit(x, segment, 1)
        linear_fit = np.polyval(coeffs, x)
        residuals = np.mean(np.abs(segment - linear_fit))
    else:
        residuals = 0

    # 平均加速度（滑窗）
    segment_acc = full_acceleration[start_idx:end_idx + 1]
    avg_acceleration = compute_windowed_acceleration(segment_acc)

    is_peak_to_valley = segment_info['start_type'] == '峰值' and segment_info['end_type'] == '谷值'
    is_valley_to_peak = segment_info['start_type'] == '谷值' and segment_info['end_type'] == '峰值'

    features = {
        'amplitude_change': amplitude_change,
        'slope': slope,
        'area': area,
        'avg_change_rate': avg_change_rate,
        'std_change': std_change,
        'residuals': residuals,
        'avg_acceleration': avg_acceleration,
        'is_peak_to_valley': is_peak_to_valley,
        'is_valley_to_peak': is_valley_to_peak,
        'segment_type': '下降段' if is_peak_to_valley else '上升段',
        'start_idx': start_idx,
        'end_idx': end_idx
    }

    return features



def visualize_segments(data, all_segments, title="波形段识别结果", output_file=None):
    """可视化所有检测到的波形段"""
    plt.figure(figsize=(15, 8))

    # 绘制所有波形段
    for segment in all_segments:
        start_idx = segment['start_idx']
        end_idx = segment['end_idx']
        is_decline = segment['start_type'] == '峰值' and segment['end_type'] == '谷值'

        # 根据段类型确定颜色
        if is_decline:
            color = 'red'
        else:
            color = 'green'

        # 绘制波形段
        plt.plot(range(start_idx, end_idx + 1), data[start_idx:end_idx + 1],
                 color=color, linewidth=2.0)

    # 添加图例
    from matplotlib.lines import Line2D
    legend_elements = [
        Line2D([0], [0], color='red', lw=2.0, label='下降段（从峰值到谷值）'),
        Line2D([0], [0], color='green', lw=2.0, label='上升段（从谷值到峰值）')
    ]
    plt.legend(handles=legend_elements, loc='upper right')

    plt.title(title)
    plt.xlabel('样本点索引')
    plt.ylabel('幅度值')
    plt.grid(True, linestyle='--', alpha=0.3)

    if output_file:
        plt.savefig(output_file, dpi=300, bbox_inches='tight')
        print(f"已保存可视化结果到: {output_file}")
        plt.close()
    else:
        plt.show()


def process_all_files(data_dir, output_dir, prominence=12.0, distance=50):
    """处理文件夹中的所有EOG数据文件"""
    os.makedirs(output_dir, exist_ok=True)
    all_features = []

    # 获取所有.txt文件
    file_paths = [os.path.join(data_dir, f) for f in os.listdir(data_dir)
                  if f.endswith('.txt')]

    for file_path in file_paths:
        file_name = os.path.basename(file_path)
        print(f"处理文件: {file_name}")

        # 读取数据
        data = read_data_file(file_path)

        # 计算整段数据的加速度
        full_acceleration = compute_acceleration_full(data, window_time=1.0, fs=510)

        # 找出峰值和谷值
        peaks, valleys = find_peaks_and_valleys(data, prominence=prominence, distance=distance)

        # 提取波形段
        segments = extract_segments(data, peaks, valleys)

        print(f"  识别到 {len(segments)} 个波形段 (峰值: {len(peaks)}, 谷值: {len(valleys)})")

        # 为每个段计算特征
        file_features = []
        for segment_info in segments:
            features = calculate_segment_features(segment_info, full_acceleration)
            features['file_name'] = file_name
            file_features.append(features)

        # 保存每个文件的可视化结果
        output_file = os.path.join(output_dir, f"{os.path.splitext(file_name)[0]}_segments.png")
        visualize_segments(data, segments,
                           title=f"文件 {file_name} 的波形段识别结果",
                           output_file=output_file)

        all_features.extend(file_features)

    return all_features


# 标记异常波形段
def label_abnormal_segments(features_list, fs=510):
    """标记异常波形段：仅当2秒内连续出现多个下降段时才标记为异常"""
    print("\n使用连续下降段策略进行异常标记...")

    # 获取所有下降段并按时间排序
    decline_segments = sorted(
        [f for f in features_list if f['is_peak_to_valley']],
        key=lambda x: x['start_idx']
    )
    abnormal_ids = set()#创建空集合

    for i in range(len(decline_segments)):
        start_i = decline_segments[i]['start_idx']
        for j in range(i + 1, len(decline_segments)):
            start_j = decline_segments[j]['start_idx']
            if start_j - start_i <= 1 * fs:  # 2秒内
                abnormal_ids.add(id(decline_segments[i]))
                abnormal_ids.add(id(decline_segments[j]))
            else:
                break  # 超出3秒就停止

    # 标记异常
    for f in features_list:
        f['abnormal'] = 1 if id(f) in abnormal_ids else 0

    # 打印统计信息
    normal_count = sum(1 for f in features_list if f['abnormal'] == 0)
    abnormal_count = sum(1 for f in features_list if f['abnormal'] == 1)

    print(f"标记完成: 共 {len(features_list)} 个波形段")
    print(f"  正常波形段: {normal_count} ({normal_count / len(features_list) * 100:.1f}%)")
    print(f"  异常波形段: {abnormal_count} ({abnormal_count / len(features_list) * 100:.1f}%)")

    return features_list



def train_model(features_list, model_output_dir):
    """根据标记的波形段训练机器学习模型"""
    os.makedirs(model_output_dir, exist_ok=True)

    # === 数据准备（与你原来的保持一致）===
    df = pd.DataFrame(features_list)

    # 输出 DataFrame 预览
    print("DataFrame 预览（前10行）：")
    print(df.head(10).to_string())

    feature_columns = [
        'amplitude_change', 'slope', 'area',
        'avg_change_rate',  'std_change', 'residuals',
        'avg_acceleration',
        'is_peak_to_valley', 'is_valley_to_peak'
    ]

    # 将布尔特征转换为整数
    for col in ['is_peak_to_valley', 'is_valley_to_peak']:
        df[col] = df[col].astype(int)

    X = df[feature_columns]
    y = df['abnormal']

    # 输出特征矩阵 X 预览
    print("\n特征矩阵 X 预览（前10行）：")
    print(X.head(10).to_string())

    # 输出标签向量 y 预览
    print("\n标签向量 y 预览（前10行）：")
    print(y.head(10).to_string())

    # 分割训练集和测试集
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.3, random_state=42, stratify=y
    )

    # 标准化特征
    scaler = StandardScaler()
    X_train_scaled = scaler.fit_transform(X_train)
    X_test_scaled = scaler.transform(X_test)

    # 定义随机森林分类器
    clf = RandomForestClassifier(random_state=42, class_weight='balanced')

    # 使用GridSearchCV进行超参数调优
    param_grid = {
        'n_estimators': [80, 90,100, 110,120],  # 树的数量
        'max_depth': [1,3,5,8,10],  # 树的深度
        'min_samples_leaf': [2,3,4,5,6] , # 叶节点的最小样本数
        'class_weight':['balanced',None]
    }

    grid_search = GridSearchCV(clf, param_grid, cv=5, scoring='accuracy', n_jobs=1)
    grid_search.fit(X_train_scaled, y_train)

    # 输出最佳参数
    print("最佳超参数组合：", grid_search.best_params_)

    # 获取最佳模型
    best_clf = grid_search.best_estimator_


    # 预测和评估
    y_pred = best_clf.predict(X_test_scaled)
    y_proba = best_clf.predict_proba(X_test_scaled)[:, 1]  # 获取正类的概率

    # --- 1. 打印分类报告 ---
    print("\n分类报告：")
    classes = ['正常', '异常']
    print(classification_report(y_test, y_pred, target_names=classes,digits=4 ))

    # --- 2. 绘制 ROC 曲线 ---
    fpr, tpr, thresholds = roc_curve(y_test, y_proba)
    roc_auc = auc(fpr, tpr)

    # --- 保存 ROC 曲线数据到 txt 文件 ---
    roc_data = np.vstack([fpr, tpr, thresholds]).T
    roc_txt_path = os.path.join(model_output_dir, 'roc_data.txt')
    np.savetxt(roc_txt_path,
               roc_data,
               header='fpr\ttpr\tthreshold',
               fmt='%.6f',
               delimiter='\t')
    print(f"已保存 ROC 数据到: {roc_txt_path}")

    plt.figure(figsize=(8, 6))
    plt.plot(fpr, tpr, linestyle='-', label=f'ROC 曲线 (AUC = {roc_auc:.3f})')
    plt.plot([0, 1], [0, 1], linestyle='--', label='随机猜测')
    plt.xlabel('假阳性率（FPR）')
    plt.ylabel('真正率（TPR）')
    plt.title('ROC 曲线')
    plt.legend(loc='lower right')
    plt.grid(alpha=0.3)
    plt.show()

    # --- 3. （可选）绘制学习曲线 ---
    from sklearn.model_selection import learning_curve
    train_sizes, train_scores, valid_scores = learning_curve(
        best_clf, X_train_scaled, y_train,
        train_sizes=np.linspace(0.1, 1.0, 5),
        cv=5, scoring='accuracy', n_jobs=1
    )
    train_mean = np.mean(train_scores, axis=1)
    valid_mean = np.mean(valid_scores, axis=1)
    plt.figure(figsize=(8, 6))
    plt.plot(train_sizes, train_mean, marker='o', label='训练得分')
    plt.plot(train_sizes, valid_mean, marker='s', label='交叉验证得分')
    plt.xlabel('训练集大小')
    plt.ylabel('准确率')
    plt.title('学习曲线')
    plt.legend(loc='best')
    plt.grid(alpha=0.3)
    plt.show()

    # --- 4. 绘制 max_depth 验证曲线 ---
    from sklearn.model_selection import validation_curve
    param_range = np.arange(1, 11)  # 可以根据需要扩到更大
    # 去掉 max_depth 参数，保留其他最佳参数
    base_params = {k: v for k, v in best_clf.get_params().items() if k != 'max_depth'}
    train_scores, val_scores = validation_curve(
        RandomForestClassifier(**base_params, random_state=42),
        X_train_scaled, y_train,
        param_name="max_depth", param_range=param_range,
        cv=5, scoring="accuracy", n_jobs=1
    )
    train_mean = np.mean(train_scores, axis=1)
    val_mean = np.mean(val_scores, axis=1)

    plt.figure(figsize=(8, 6))
    plt.plot(param_range, train_mean, marker='o', label='训练得分')
    plt.plot(param_range, val_mean, marker='s', label='交叉验证得分')
    plt.xlabel('max_depth')
    plt.ylabel('准确率')
    plt.title('max_depth 验证曲线')
    plt.legend(loc='best')
    plt.grid(alpha=0.3)
    plt.show()

    # 计算准确率
    accuracy = accuracy_score(y_test, y_pred)
    print(f"\n测试集准确率: {accuracy:.4f}")

    # 可视化：混淆矩阵
    conf_matrix = confusion_matrix(y_test, y_pred)
    plt.figure(figsize=(10, 8))
    classes = ['正常', '异常']
    if len(np.unique(y_test)) > 1:  # 确保有两个类别
        cm_percent_row = conf_matrix.astype('float') / conf_matrix.sum(axis=1)[:, np.newaxis] * 100
        cm_percent_total = conf_matrix.astype('float') / conf_matrix.sum() * 100
        correct_percent = (conf_matrix[0, 0] + conf_matrix[1, 1]) / conf_matrix.sum() * 100
        incorrect_percent = 100 - correct_percent
        fig, ax = plt.subplots(figsize=(10, 8))
        im = ax.imshow(conf_matrix, interpolation='nearest', cmap=plt.cm.Blues)
        ax.figure.colorbar(im, ax=ax)
        ax.set(xticks=np.arange(conf_matrix.shape[1]),
               yticks=np.arange(conf_matrix.shape[0]),
               xticklabels=classes, yticklabels=classes,
               ylabel='真实标签',
               xlabel='预测标签')
        thresh = conf_matrix.max() / 2.
        for i in range(conf_matrix.shape[0]):
            for j in range(conf_matrix.shape[1]):
                ax.text(j, i,
                        f"{cm_percent_total[i, j]:.1f}%",
                        ha="center", va="center",
                        color="white" if conf_matrix[i, j] > thresh else "black",
                        fontsize=12)
        plt.title(f'混淆矩阵\n正确分类: {correct_percent:.1f}%, 错误分类: {incorrect_percent:.1f}%')
        plt.show()

    return best_clf, scaler, feature_columns
    #return clf, scaler, feature_columns


def main():
    # 设置参数
    data_dir = 'eog_data'
    output_dir = 'eog_data_analysis'
    model_output_dir = 'models_shaixuan'
    prominence = 12.0  # 峰值检测的显著性阈值
    distance = 50  # 峰值检测的最小距离

    # —— 缓存逻辑 ——
    feature_cache = 'features.pkl'
    if os.path.exists(feature_cache):
        # 如果缓存文件存在，就直接加载
        all_features = joblib.load(feature_cache)
        print(f"已加载缓存特征，共 {len(all_features)} 条")
    else:
        # 否则，跑第1步并缓存
        print("\n第1步: 处理EOG数据文件并提取波形段...")
        all_features = process_all_files(data_dir, output_dir, prominence, distance)
        joblib.dump(all_features, feature_cache)
        print(f"提取完毕并缓存，共 {len(all_features)} 条")

    # 标记异常波形段
    print("\n第2步: 标记正常和异常波形段...")
    labeled_features = label_abnormal_segments(all_features)

    # 训练机器学习模型
    print("\n第3步: 训练机器学习模型...")
    clf, scaler, feature_names = train_model(labeled_features, model_output_dir)

    print("\n=============================================================")
    print("处理完成! 现在可以使用训练好的模型分析新的EOG数据")
    print("=============================================================")


if __name__ == "__main__":
    main()