#if os(iOS)
//
//  PlayButton.swift
//  video_player
//
//  Created by Sunnatillo Shavkatov on 23/10/22.
//

import Foundation
import UIKit

@IBDesignable
class IconButton: UIButton {
    private var imageInset: CGFloat = 12

    override init(frame: CGRect) {
        super.init(frame: frame)
        shared()
    }

    /// Icon button with an optional symmetric image inset (default inset is 12).
    convenience init(icon: UIImage?, inset: CGFloat? = nil) {
        self.init(frame: .zero)
        setImage(icon, for: .normal)
        if let inset {
            imageInset = inset
        }
    }

    required init?(coder aDecoder: NSCoder) {
        super.init(coder: aDecoder)
        shared()
    }
    
    override func prepareForInterfaceBuilder() {
        super.prepareForInterfaceBuilder()
        shared()
    }
    
    func shared() {
        self.tintColor = .white
        self.layer.zPosition = 3
        self.backgroundColor = .clear
        self.imageView?.contentMode = .scaleAspectFit
        self.layer.cornerRadius = 8
        self.snp.makeConstraints { make in
            make.width.equalTo(48)
            make.height.equalTo(48)
        }
    }

    /// Centers the icon inside the inset area: a larger icon shrinks to fit, a smaller one keeps its size.
    override func layoutSubviews() {
        super.layoutSubviews()
        guard let imageView, let iconSize = currentImage?.size else { return }
        let area = bounds.insetBy(dx: imageInset, dy: imageInset)
        let size = CGSize(width: min(iconSize.width, area.width), height: min(iconSize.height, area.height))
        imageView.frame = CGRect(
            x: area.midX - size.width / 2,
            y: area.midY - size.height / 2,
            width: size.width,
            height: size.height
        )
    }
}

#endif
