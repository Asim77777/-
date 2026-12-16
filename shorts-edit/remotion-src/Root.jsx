import React from 'react';
import {Composition} from 'remotion';
import {Short, FPS} from './Main';
const D = Math.ceil(52.15 * FPS);
export const Root = () => (<>
  <Composition id="V1" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'light'}} />
  <Composition id="V2" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'dark'}} />
  <Composition id="V3" component={Short} durationInFrames={D} fps={FPS} width={1080} height={1920} defaultProps={{variant: 'overlay'}} />
</>);
